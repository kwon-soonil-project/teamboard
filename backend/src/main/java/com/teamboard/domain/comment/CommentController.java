package com.teamboard.domain.comment;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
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

import com.teamboard.domain.comment.dto.CommentDtos.CommentResponse;
import com.teamboard.domain.comment.dto.CommentDtos.CreateRequest;
import com.teamboard.domain.comment.dto.CommentDtos.UpdateRequest;
import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

/** 문서·작업 댓글 API. AI 에이전트도 같은 경로로 씁니다. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @GetMapping
    public List<CommentResponse> list(@PathVariable Long projectId, @RequestParam CommentTargetType targetType,
            @RequestParam Long targetId) {
        return commentService.list(projectId, CurrentUser.id(), targetType, targetId);
    }

    @GetMapping("/counts")
    public Map<Long, Long> counts(@PathVariable Long projectId, @RequestParam CommentTargetType targetType) {
        return commentService.counts(projectId, CurrentUser.id(), targetType);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(@PathVariable Long projectId, @Validated @RequestBody CreateRequest req) {
        return commentService.create(projectId, CurrentUser.id(), req);
    }

    @PatchMapping("/{commentId}")
    public CommentResponse update(@PathVariable Long projectId, @PathVariable Long commentId,
            @Validated @RequestBody UpdateRequest req) {
        return commentService.update(projectId, CurrentUser.id(), commentId, req);
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long commentId) {
        commentService.delete(projectId, CurrentUser.id(), commentId);
    }
}
