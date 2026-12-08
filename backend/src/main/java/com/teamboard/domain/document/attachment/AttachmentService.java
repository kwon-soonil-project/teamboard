package com.teamboard.domain.document.attachment;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttachmentService {

    /** 첨부 1개당 최대 크기 (설계 문서: 20MB) */
    public static final long MAX_SIZE = 20L * 1024 * 1024;

    private final AttachmentRepository attachmentRepository;
    private final DocumentRepository documentRepository;
    private final AttachmentStorage storage;
    private final ProjectAccess projectAccess;

    public List<AttachmentDto> list(Long projectId, Long docId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        requireDocument(projectId, docId);
        return attachmentRepository.findByTargetTypeAndTargetIdOrderByIdAsc(Attachment.TargetType.DOCUMENT, docId)
                .stream().map(AttachmentDto::of).toList();
    }

    @Transactional
    public AttachmentDto upload(Long projectId, Long docId, Long userId, MultipartFile file) {
        projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        requireDocument(projectId, docId);
        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "파일을 골라 주세요.");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ApiException(ErrorCode.ATTACHMENT_TOO_LARGE, "첨부파일은 1개당 20MB까지 올릴 수 있습니다.");
        }
        String fileName = cleanFileName(file.getOriginalFilename());
        String key = "projects/%d/documents/%d/%s".formatted(projectId, docId, UUID.randomUUID());
        String contentType = StringUtils.hasText(file.getContentType()) ? file.getContentType()
                : "application/octet-stream";
        try {
            storage.put(key, file.getInputStream(), file.getSize(), contentType);
        } catch (IOException e) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "파일을 읽지 못했습니다.");
        }
        // DB 저장이 실패하면 올린 파일도 지웁니다.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storage.delete(key);
                }
            }
        });
        Attachment saved = attachmentRepository.save(new Attachment(projectId, Attachment.TargetType.DOCUMENT, docId,
                fileName, contentType, file.getSize(), key, userId));
        return AttachmentDto.of(saved);
    }

    public Attachment getForDownload(Long projectId, Long attachmentId, Long userId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Attachment a = requireAttachment(projectId, attachmentId);
        requireDocument(projectId, a.getTargetId());
        return a;
    }

    /** EDITOR 는 본인이 올린 것만, MANAGER 는 모두 삭제 */
    @Transactional
    public void delete(Long projectId, Long attachmentId, Long userId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.EDITOR);
        Attachment a = requireAttachment(projectId, attachmentId);
        if (!role.atLeast(ProjectRole.MANAGER) && !a.getUploaderId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 올린 파일만 삭제할 수 있습니다.");
        }
        attachmentRepository.delete(a);
        String key = a.getStorageKey();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storage.delete(key);
            }
        });
    }

    private void requireDocument(Long projectId, Long docId) {
        documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(docId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND, "문서를 찾을 수 없습니다."));
    }

    private Attachment requireAttachment(Long projectId, Long attachmentId) {
        return attachmentRepository.findByIdAndProjectId(attachmentId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.ATTACHMENT_NOT_FOUND, "첨부파일을 찾을 수 없습니다."));
    }

    static String cleanFileName(String original) {
        String name = StringUtils.hasText(original) ? StringUtils.getFilename(original.replace('\\', '/')) : null;
        if (!StringUtils.hasText(name)) {
            name = "file";
        }
        name = name.replaceAll("[\\p{Cntrl}]", "");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
