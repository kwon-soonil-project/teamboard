package com.teamboard.domain.document.template;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.document.Document;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.document.category.DocumentCategoryService;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentTemplateService {

    private final DocumentTemplateRepository templateRepository;
    private final DocumentRepository documentRepository;
    private final ProjectAccess projectAccess;
    private final DocumentCategoryService categoryService;

    public List<DocumentTemplateDto.Response> list(Long projectId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        return templateRepository.findUsable(projectId).stream().map(DocumentTemplateDto.Response::of).toList();
    }

    @Transactional
    public DocumentTemplateDto.Response create(Long projectId, Long userId, DocumentTemplateDto.CreateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        categoryService.requireValid(projectId, req.category());
        String content = req.content();
        if (req.sourceDocumentId() != null) {
            Document source = documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(req.sourceDocumentId(), projectId)
                    .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
            content = source.getContent();
        }
        DocumentTemplate saved = templateRepository.save(new DocumentTemplate(projectId, req.name().trim(),
                req.description(), req.category(), Objects.requireNonNullElse(content, ""), userId));
        return DocumentTemplateDto.Response.of(saved);
    }

    /** 프로젝트 템플릿 삭제. 기본 템플릿은 지울 수 없습니다. EDITOR 는 본인이 만든 것만. */
    @Transactional
    public void delete(Long projectId, Long templateId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        DocumentTemplate template = templateRepository.findById(templateId)
                .filter(t -> projectId.equals(t.getProjectId()))
                .orElseThrow(() -> new ApiException(ErrorCode.TEMPLATE_NOT_FOUND, "템플릿을 찾을 수 없습니다."));
        if (!role.atLeast(ProjectRole.MANAGER) && !userId.equals(template.getCreatedBy())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 만든 템플릿만 삭제할 수 있습니다.");
        }
        templateRepository.delete(template);
    }

    /** 문서를 만들 때 쓸 수 있는 템플릿인지 확인합니다(기본 템플릿 또는 같은 프로젝트). */
    public DocumentTemplate getUsable(Long projectId, Long templateId) {
        return templateRepository.findById(templateId)
                .filter(t -> t.isBuiltIn() || projectId.equals(t.getProjectId()))
                .orElseThrow(() -> new ApiException(ErrorCode.TEMPLATE_NOT_FOUND, "템플릿을 찾을 수 없습니다."));
    }
}
