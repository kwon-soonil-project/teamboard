package com.teamboard.domain.document.revision;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import com.teamboard.domain.document.Document;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.document.collab.CollabClient;
import com.teamboard.domain.document.collab.CollabProperties;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 문서 버전 기록.
 * <ul>
 *   <li>자동: 편집 내용이 저장될 때 마지막 버전에서 {@code teamboard.collab.auto-revision-interval}(10분)이 지났고 내용이 바뀌었으면 남깁니다.</li>
 *   <li>직접: "버전 저장" 버튼. collab 서버에 먼저 즉시 저장을 요청해 방금 입력한 내용까지 담습니다.</li>
 *   <li>복원: 고른 버전 내용으로 문서를 바꾸고(접속자 화면에도 반영), 복원 기록을 새 버전으로 남깁니다.</li>
 * </ul>
 * collab 서버 호출은 그 서버가 다시 Spring 내부 API 를 부르므로, 트랜잭션 밖에서 합니다.
 */
@Service
public class DocumentRevisionService {

    private final DocumentRevisionRepository revisionRepository;
    private final DocumentRepository documentRepository;
    private final ProjectAccess projectAccess;
    private final CollabClient collabClient;
    private final CollabProperties collabProperties;
    private final TransactionTemplate tx;

    public DocumentRevisionService(DocumentRevisionRepository revisionRepository,
            DocumentRepository documentRepository, ProjectAccess projectAccess, CollabClient collabClient,
            CollabProperties collabProperties, PlatformTransactionManager transactionManager) {
        this.revisionRepository = revisionRepository;
        this.documentRepository = documentRepository;
        this.projectAccess = projectAccess;
        this.collabClient = collabClient;
        this.collabProperties = collabProperties;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Transactional(readOnly = true)
    public List<DocumentRevisionDto.Summary> list(Long projectId, Long docId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        requireDocument(projectId, docId);
        return revisionRepository.findByDocumentIdOrderByRevisionNoDesc(docId).stream()
                .map(DocumentRevisionDto.Summary::of).toList();
    }

    @Transactional(readOnly = true)
    public DocumentRevisionDto.Detail get(Long projectId, Long docId, int revisionNo, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        requireDocument(projectId, docId);
        return DocumentRevisionDto.Detail.of(requireRevision(docId, revisionNo));
    }

    /** "버전 저장" */
    public DocumentRevisionDto.Summary create(Long projectId, Long docId, Long userId, String changeNote) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        requireDocument(projectId, docId);
        collabClient.flush(docId);
        String note = StringUtils.hasText(changeNote) ? changeNote.trim() : null;
        return tx.execute(status -> DocumentRevisionDto.Summary.of(record(docId, userId, note, false)));
    }

    /** 고른 버전으로 복원 */
    public DocumentRevisionDto.Summary restore(Long projectId, Long docId, int revisionNo, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        requireDocument(projectId, docId);
        DocumentRevision target = Objects.requireNonNull(
                tx.execute(status -> {
                    DocumentRevision r = requireRevision(docId, revisionNo);
                    r.getYjsState(); // 지연 로딩 값 미리 읽기
                    return r;
                }));

        // 접속 중인 사람이 있으면 collab 서버가 메모리의 문서를 바꾸고 바로 저장합니다.
        boolean applied = collabClient.replace(docId, target.getYjsState(), target.getContent(), userId);
        return tx.execute(status -> {
            if (!applied) {
                // collab 서버가 꺼져 있으면 DB 를 직접 바꿉니다. (다음에 문서를 열 때 이 상태로 시작)
                documentRepository.updateContent(docId, target.getYjsState(), target.getContent(), userId,
                        LocalDateTime.now());
            }
            return DocumentRevisionDto.Summary.of(
                    record(docId, userId, "버전 " + revisionNo + " 복원", false));
        });
    }

    /** 본문 저장 때 호출. 마지막 버전에서 일정 시간이 지났고 내용이 바뀌었으면 자동 버전을 남깁니다. */
    @Transactional
    public void recordAutoRevisionIfDue(Long docId, Long editorId) {
        Document doc = documentRepository.findByIdForUpdate(docId).orElseThrow();
        Optional<DocumentRevision> latest = revisionRepository.findFirstByDocumentIdOrderByRevisionNoDesc(docId);
        if (latest.isPresent()) {
            LocalDateTime dueAt = latest.get().getCreatedAt().plus(collabProperties.autoRevisionInterval());
            if (LocalDateTime.now().isBefore(dueAt) || Objects.equals(latest.get().getContent(), doc.getContent())) {
                return;
            }
        }
        save(doc, editorId, "자동 저장", true);
    }

    /** 지금 문서 상태를 새 버전으로 남깁니다. (트랜잭션 안에서 호출) */
    private DocumentRevision record(Long docId, Long editorId, String note, boolean auto) {
        Document doc = documentRepository.findByIdForUpdate(docId).orElseThrow();
        return save(doc, editorId, note, auto);
    }

    private DocumentRevision save(Document doc, Long editorId, String note, boolean auto) {
        int next = revisionRepository.findMaxRevisionNo(doc.getId()) + 1;
        return revisionRepository.save(new DocumentRevision(doc.getId(), next, doc.getTitle(), doc.getContent(),
                doc.getYjsState(), editorId, note, auto));
    }

    private Document requireDocument(Long projectId, Long docId) {
        return documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(docId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
    }

    private DocumentRevision requireRevision(Long docId, int revisionNo) {
        return revisionRepository.findByDocumentIdAndRevisionNo(docId, revisionNo)
                .orElseThrow(() -> new ApiException(ErrorCode.REVISION_NOT_FOUND, "버전을 찾을 수 없습니다."));
    }
}
