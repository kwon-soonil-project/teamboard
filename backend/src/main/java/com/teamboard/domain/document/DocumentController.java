package com.teamboard.domain.document;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.document.collab.CollabTicketService;
import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;
    private final CollabTicketService collabTicketService;

    /** 문서 목록(평평한 목록, parentId 로 트리 구성). ?category=PLAN&q=검색어 */
    @GetMapping
    public List<DocumentDto.Summary> list(@PathVariable Long projectId,
            @RequestParam(required = false) DocumentCategory category,
            @RequestParam(required = false) String q) {
        return documentService.list(projectId, CurrentUser.id(), category, q);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentDto.Detail create(@PathVariable Long projectId,
            @Valid @RequestBody DocumentDto.CreateRequest req) {
        return documentService.create(projectId, CurrentUser.id(), req);
    }

    @GetMapping("/{docId}")
    public DocumentDto.Detail get(@PathVariable Long projectId, @PathVariable Long docId) {
        return documentService.get(projectId, docId, CurrentUser.id());
    }

    /** 제목·카테고리 수정 (본문은 동시 편집 서버로) */
    @PatchMapping("/{docId}")
    public DocumentDto.Detail update(@PathVariable Long projectId, @PathVariable Long docId,
            @Valid @RequestBody DocumentDto.UpdateRequest req) {
        return documentService.update(projectId, docId, CurrentUser.id(), req);
    }

    @PatchMapping("/{docId}/move")
    public DocumentDto.Detail move(@PathVariable Long projectId, @PathVariable Long docId,
            @Valid @RequestBody DocumentDto.MoveRequest req) {
        return documentService.move(projectId, docId, CurrentUser.id(), req);
    }

    @DeleteMapping("/{docId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long docId) {
        documentService.delete(projectId, docId, CurrentUser.id());
    }

    /** 동시 편집 서버 접속권 발급. 편집기가 열릴 때마다 받아 Hocuspocus 에 token 으로 넘깁니다. */
    @PostMapping("/{docId}/collab-ticket")
    public DocumentDto.CollabTicket collabTicket(@PathVariable Long projectId, @PathVariable Long docId) {
        return collabTicketService.issue(projectId, docId, CurrentUser.id());
    }

    /** Markdown 파일로 내려받기 */
    @GetMapping("/{docId}/export")
    public ResponseEntity<String> export(@PathVariable Long projectId, @PathVariable Long docId) {
        Document doc = documentService.getForExport(projectId, docId, CurrentUser.id());
        String fileName = doc.getTitle().replaceAll("[\\\\/:*?\"<>|]", "_") + ".md";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(doc.getContent() == null ? "" : doc.getContent());
    }
}
