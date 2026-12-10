package com.teamboard.domain.document.category;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class DocumentCategoryController {

    private final DocumentCategoryService categoryService;

    /** 팀 설정 화면용 */
    @GetMapping("/api/v1/teams/{teamId}/document-categories")
    public List<DocumentCategoryDto.Response> listForTeam(@PathVariable Long teamId) {
        return categoryService.listForTeam(teamId, CurrentUser.id());
    }

    /** 문서 화면용 (프로젝트가 속한 팀의 카테고리) */
    @GetMapping("/api/v1/projects/{projectId}/document-categories")
    public List<DocumentCategoryDto.Response> listForProject(@PathVariable Long projectId) {
        return categoryService.listForProject(projectId, CurrentUser.id());
    }

    @PostMapping("/api/v1/teams/{teamId}/document-categories")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentCategoryDto.Response create(@PathVariable Long teamId,
            @Valid @RequestBody DocumentCategoryDto.NameRequest req) {
        return categoryService.create(teamId, CurrentUser.id(), req.name());
    }

    @PatchMapping("/api/v1/teams/{teamId}/document-categories/{code}")
    public DocumentCategoryDto.Response rename(@PathVariable Long teamId, @PathVariable String code,
            @Valid @RequestBody DocumentCategoryDto.NameRequest req) {
        return categoryService.rename(teamId, CurrentUser.id(), code, req.name());
    }
}
