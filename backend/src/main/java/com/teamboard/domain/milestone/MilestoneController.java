package com.teamboard.domain.milestone;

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

import com.teamboard.domain.milestone.dto.MilestoneCreateRequest;
import com.teamboard.domain.milestone.dto.MilestoneResponse;
import com.teamboard.domain.milestone.dto.MilestoneUpdateRequest;
import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/milestones")
@RequiredArgsConstructor
public class MilestoneController {

    private final MilestoneService milestoneService;

    @GetMapping
    public List<MilestoneResponse> list(@PathVariable Long projectId) {
        return milestoneService.list(projectId, CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MilestoneResponse create(@PathVariable Long projectId, @Validated @RequestBody MilestoneCreateRequest req) {
        return milestoneService.create(projectId, CurrentUser.id(), req);
    }

    @PatchMapping("/{milestoneId}")
    public MilestoneResponse update(@PathVariable Long projectId, @PathVariable Long milestoneId,
            @Validated @RequestBody MilestoneUpdateRequest req) {
        return milestoneService.update(projectId, CurrentUser.id(), milestoneId, req);
    }

    @DeleteMapping("/{milestoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long milestoneId) {
        milestoneService.delete(projectId, CurrentUser.id(), milestoneId);
    }
}
