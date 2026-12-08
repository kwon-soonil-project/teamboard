package com.teamboard.domain.label;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/labels")
@RequiredArgsConstructor
public class LabelController {

    private final LabelService labelService;

    @GetMapping
    public List<LabelDto.Response> list(@PathVariable Long projectId) {
        return labelService.list(projectId, CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LabelDto.Response create(@PathVariable Long projectId,
            @Validated @RequestBody LabelDto.CreateRequest req) {
        return labelService.create(projectId, CurrentUser.id(), req);
    }

    @PatchMapping("/{labelId}")
    public LabelDto.Response update(@PathVariable Long projectId, @PathVariable Long labelId,
            @Validated @RequestBody LabelDto.UpdateRequest req) {
        return labelService.update(projectId, CurrentUser.id(), labelId, req);
    }

    @DeleteMapping("/{labelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long labelId) {
        labelService.delete(projectId, CurrentUser.id(), labelId);
    }
}
