package com.teamboard.domain.document.revision;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/documents/{docId}/revisions")
@RequiredArgsConstructor
public class DocumentRevisionController {

    private final DocumentRevisionService revisionService;

    @GetMapping
    public List<DocumentRevisionDto.Summary> list(@PathVariable Long projectId, @PathVariable Long docId) {
        return revisionService.list(projectId, docId, CurrentUser.id());
    }

    /** "버전 저장" */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentRevisionDto.Summary create(@PathVariable Long projectId, @PathVariable Long docId,
            @Valid @RequestBody(required = false) DocumentRevisionDto.CreateRequest req) {
        return revisionService.create(projectId, docId, CurrentUser.id(), req == null ? null : req.changeNote());
    }

    @GetMapping("/{revisionNo}")
    public DocumentRevisionDto.Detail get(@PathVariable Long projectId, @PathVariable Long docId,
            @PathVariable int revisionNo) {
        return revisionService.get(projectId, docId, revisionNo, CurrentUser.id());
    }

    @PostMapping("/{revisionNo}/restore")
    public DocumentRevisionDto.Summary restore(@PathVariable Long projectId, @PathVariable Long docId,
            @PathVariable int revisionNo) {
        return revisionService.restore(projectId, docId, revisionNo, CurrentUser.id());
    }
}
