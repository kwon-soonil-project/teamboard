package com.teamboard.domain.document.attachment;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final AttachmentStorage storage;

    @GetMapping("/documents/{docId}/attachments")
    public List<AttachmentDto> list(@PathVariable Long projectId, @PathVariable Long docId) {
        return attachmentService.list(projectId, docId, CurrentUser.id());
    }

    /** multipart/form-data, 필드 이름 file. 1개당 20MB까지. */
    @PostMapping(path = "/documents/{docId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentDto upload(@PathVariable Long projectId, @PathVariable Long docId,
            @RequestParam("file") MultipartFile file) {
        return attachmentService.upload(projectId, docId, CurrentUser.id(), file);
    }

    /** 권한 확인 뒤 스토리지에서 읽어 그대로 내려 줍니다. */
    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long projectId,
            @PathVariable Long attachmentId) {
        Attachment a = attachmentService.getForDownload(projectId, attachmentId, CurrentUser.id());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .contentLength(a.getSize())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.getFileName(), StandardCharsets.UTF_8).build()
                                .toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(storage.get(a.getStorageKey())));
    }

    @DeleteMapping("/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long attachmentId) {
        attachmentService.delete(projectId, attachmentId, CurrentUser.id());
    }
}
