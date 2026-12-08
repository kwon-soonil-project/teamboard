package com.teamboard.domain.task;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.task.dto.TaskCreateRequest;
import com.teamboard.domain.task.dto.TaskMoveRequest;
import com.teamboard.domain.task.dto.TaskResponse;
import com.teamboard.domain.task.dto.TaskSearchCondition;
import com.teamboard.domain.task.dto.TaskUpdateRequest;
import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping("/projects/{projectId}/tasks")
    public List<TaskResponse> list(@PathVariable Long projectId, @ModelAttribute TaskSearchCondition condition) {
        return taskService.list(projectId, CurrentUser.id(), condition);
    }

    @PostMapping("/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@PathVariable Long projectId, @Validated @RequestBody TaskCreateRequest req) {
        return taskService.create(projectId, CurrentUser.id(), req);
    }

    @GetMapping("/projects/{projectId}/tasks/{taskId}")
    public TaskResponse get(@PathVariable Long projectId, @PathVariable Long taskId) {
        return taskService.get(projectId, CurrentUser.id(), taskId);
    }

    @PatchMapping("/projects/{projectId}/tasks/{taskId}")
    public TaskResponse update(@PathVariable Long projectId, @PathVariable Long taskId,
            @Validated @RequestBody TaskUpdateRequest req) {
        return taskService.update(projectId, CurrentUser.id(), taskId, req);
    }

    @PatchMapping("/projects/{projectId}/tasks/{taskId}/status")
    public TaskResponse move(@PathVariable Long projectId, @PathVariable Long taskId,
            @Validated @RequestBody TaskMoveRequest req) {
        return taskService.move(projectId, CurrentUser.id(), taskId, req);
    }

    @DeleteMapping("/projects/{projectId}/tasks/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId, @PathVariable Long taskId) {
        taskService.delete(projectId, CurrentUser.id(), taskId);
    }

    @GetMapping("/users/me/tasks")
    public List<TaskResponse> myTasks() {
        return taskService.myOpenTasks(CurrentUser.id());
    }
}
