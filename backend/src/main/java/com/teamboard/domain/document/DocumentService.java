package com.teamboard.domain.document;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.comment.CommentRepository;
import com.teamboard.domain.comment.CommentTargetType;
import com.teamboard.domain.document.category.DocumentCategoryService;
import com.teamboard.domain.document.template.DocumentTemplate;
import com.teamboard.domain.document.template.DocumentTemplateService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentTemplateService templateService;
    private final ProjectAccess projectAccess;
    private final ProjectEventPublisher eventPublisher;
    private final ActivityLogService activityLog;
    private final DocumentCategoryService categoryService;
    private final CommentRepository commentRepository;

    /** 문서 목록 + 문서별 댓글 수 */
    public List<DocumentDto.ListItem> list(Long projectId, Long userId, String category, String q) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        String keyword = StringUtils.hasText(q) ? q.trim() : null;
        String categoryCode = StringUtils.hasText(category) ? category : null;
        Map<Long, Long> commentCounts = new HashMap<>();
        for (Object[] row : commentRepository.countByTarget(projectId, CommentTargetType.DOCUMENT)) {
            commentCounts.put((Long) row[0], (Long) row[1]);
        }
        return documentRepository.findSummaries(projectId, categoryCode, keyword).stream()
                .map(s -> DocumentDto.ListItem.of(s, commentCounts.getOrDefault(s.id(), 0L)))
                .toList();
    }

    public DocumentDto.Detail get(Long projectId, Long docId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Document doc = getActive(projectId, docId);
        return DocumentDto.Detail.of(doc, role, canDelete(role, doc, userId));
    }

    @Transactional
    public DocumentDto.Detail create(Long projectId, Long userId, DocumentDto.CreateRequest req) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        validateParent(projectId, req.parentId(), null);
        categoryService.requireValid(projectId, req.category());

        String content = null;
        if (req.templateId() != null) {
            DocumentTemplate template = templateService.getUsable(projectId, req.templateId());
            content = template.getContent();
        }
        if (req.markdown() != null) {
            content = req.markdown();
        }
        int sortOrder = documentRepository.findMaxSortOrder(projectId, req.parentId()) + 1;
        Document doc = documentRepository.save(new Document(projectId, req.parentId(), req.title().trim(),
                req.category(), sortOrder, content, userId));

        eventPublisher.publish(projectId, ProjectEventTypes.DOCUMENT_CREATED, doc.getId(), doc.getVersion(), userId,
                summaryPayload(doc));
        activityLog.record(projectId, userId, ActivityAction.DOCUMENT_CREATED, doc.getId(), doc.getTitle(), null);
        return DocumentDto.Detail.of(doc, role, true);
    }

    @Transactional
    public DocumentDto.Detail update(Long projectId, Long docId, Long userId, DocumentDto.UpdateRequest req) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Document doc = getActive(projectId, docId);
        if (!doc.getVersion().equals(req.version())) {
            throw new ApiException(ErrorCode.DOCUMENT_CONFLICT, "다른 사람이 먼저 수정했습니다. 새로고침 후 다시 시도해 주세요.");
        }
        if (req.title() != null) {
            if (!StringUtils.hasText(req.title())) {
                throw new ApiException(ErrorCode.INVALID_INPUT, "제목을 입력해 주세요.");
            }
            doc.rename(req.title().trim());
        }
        if (req.category() != null) {
            categoryService.requireValid(projectId, req.category());
            doc.changeCategory(req.category());
        }
        documentRepository.flush(); // version 증가를 응답에 담기 위해

        eventPublisher.publish(projectId, ProjectEventTypes.DOCUMENT_UPDATED, doc.getId(), doc.getVersion(), userId,
                summaryPayload(doc));
        activityLog.record(projectId, userId, ActivityAction.DOCUMENT_UPDATED, doc.getId(), doc.getTitle(), null);
        return DocumentDto.Detail.of(doc, role, canDelete(role, doc, userId));
    }

    @Transactional
    public DocumentDto.Detail move(Long projectId, Long docId, Long userId, DocumentDto.MoveRequest req) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Document doc = getActive(projectId, docId);
        validateParent(projectId, req.parentId(), doc);
        doc.moveTo(req.parentId(), req.sortOrder());
        documentRepository.flush();

        eventPublisher.publish(projectId, ProjectEventTypes.DOCUMENT_MOVED, doc.getId(), doc.getVersion(), userId,
                summaryPayload(doc));
        activityLog.record(projectId, userId, ActivityAction.DOCUMENT_MOVED, doc.getId(), doc.getTitle(), null);
        return DocumentDto.Detail.of(doc, role, canDelete(role, doc, userId));
    }

    /** 소프트 삭제. 하위 문서도 함께 지웁니다. EDITOR 는 본인이 만든 문서만, MANAGER 는 모두. */
    @Transactional
    public void delete(Long projectId, Long docId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Document doc = getActive(projectId, docId);
        if (!canDelete(role, doc, userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 만든 문서만 삭제할 수 있습니다.");
        }
        LocalDateTime now = LocalDateTime.now();
        documentRepository.findByParentIdAndDeletedAtIsNull(doc.getId()).forEach(child -> {
            child.softDelete(now);
            eventPublisher.publish(projectId, ProjectEventTypes.DOCUMENT_DELETED, child.getId(), child.getVersion(),
                    userId, null);
        });
        doc.softDelete(now);
        eventPublisher.publish(projectId, ProjectEventTypes.DOCUMENT_DELETED, doc.getId(), doc.getVersion(), userId,
                null);
        activityLog.record(projectId, userId, ActivityAction.DOCUMENT_DELETED, doc.getId(), doc.getTitle(), null);
    }

    /** Markdown 내보내기 */
    public Document getForExport(Long projectId, Long docId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return getActive(projectId, docId);
    }

    Document getActive(Long projectId, Long docId) {
        return documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(docId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
    }

    private static boolean canDelete(ProjectRole role, Document doc, Long userId) {
        return role.atLeast(ProjectRole.MANAGER)
                || (role.atLeast(ProjectRole.EDITOR) && doc.getAuthorId().equals(userId));
    }

    /** 하위 문서는 한 단계만: 부모는 같은 프로젝트의 최상위 문서여야 하고, 하위 문서가 있는 문서는 다른 문서 밑으로 못 갑니다. */
    private void validateParent(Long projectId, Long parentId, Document moving) {
        if (parentId == null) {
            return;
        }
        if (moving != null && parentId.equals(moving.getId())) {
            throw new ApiException(ErrorCode.INVALID_DOCUMENT_PARENT, "자기 자신 밑으로 옮길 수 없습니다.");
        }
        Document parent = documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(parentId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_DOCUMENT_PARENT, "상위 문서를 찾을 수 없습니다."));
        if (parent.isChild()) {
            throw new ApiException(ErrorCode.INVALID_DOCUMENT_PARENT, "하위 문서 밑에는 문서를 둘 수 없습니다. (한 단계까지만)");
        }
        if (moving != null && documentRepository.existsByParentIdAndDeletedAtIsNull(moving.getId())) {
            throw new ApiException(ErrorCode.INVALID_DOCUMENT_PARENT, "하위 문서가 있는 문서는 다른 문서 밑으로 옮길 수 없습니다.");
        }
    }

    public static DocumentDto.Summary summaryPayload(Document d) {
        return new DocumentDto.Summary(d.getId(), d.getParentId(), d.getTitle(), d.getCategory(), d.getSortOrder(),
                d.getAuthorId(), d.getLastEditorId(), d.getCreatedAt(), d.getUpdatedAt(), d.getContentUpdatedAt());
    }
}
