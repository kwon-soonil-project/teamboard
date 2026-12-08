package com.teamboard.domain.document.markdown;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.document.markdown.DocumentMarkdownDto.AppendRequest;
import com.teamboard.domain.document.markdown.DocumentMarkdownDto.ReplaceRequest;
import com.teamboard.domain.document.markdown.DocumentMarkdownDto.Response;
import com.teamboard.global.security.CurrentUser;

/** 문서 본문 Markdown 읽기·전체 교체·덧붙이기. AI 에이전트(MCP 서버)가 씁니다. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/documents/{docId}/markdown")
public class DocumentMarkdownController {

    private final DocumentMarkdownService service;

    public DocumentMarkdownController(DocumentMarkdownService service) {
        this.service = service;
    }

    @GetMapping
    public Response read(@PathVariable Long projectId, @PathVariable Long docId) {
        return service.read(projectId, docId, CurrentUser.id());
    }

    @PutMapping
    public Response replace(@PathVariable Long projectId, @PathVariable Long docId,
            @Valid @RequestBody ReplaceRequest request) {
        return service.replace(projectId, docId, CurrentUser.id(), request);
    }

    @PostMapping("/append")
    public Response append(@PathVariable Long projectId, @PathVariable Long docId,
            @Valid @RequestBody AppendRequest request) {
        return service.append(projectId, docId, CurrentUser.id(), request);
    }
}
