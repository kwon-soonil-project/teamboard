package com.teamboard.domain.task.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.teamboard.domain.task.TaskPriority;
import com.teamboard.domain.task.TaskStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 작업 부분 수정(PATCH). 보내지 않은 필드는 null이라 그대로 둡니다.
 * <p>
 * 비울 수 있는 필드(description, milestoneId, startDate, dueDate)는 {@link Optional}입니다.
 * {@code "dueDate": null}을 보내면 Optional.empty()가 되어 값을 비웁니다.
 * (레코드로 만들면 Jackson이 빠진 Optional 필드도 empty로 채워서, 세터가 있는 클래스로 둡니다.)
 */
@Getter
@Setter
public class TaskUpdateRequest {

    @NotNull
    private Long version;

    @Size(max = 200)
    @Pattern(regexp = "(?s).*\\S.*", message = "제목을 입력해 주세요.")
    private String title;

    private Optional<String> description;
    private Optional<Long> milestoneId;
    private TaskStatus status;
    private TaskPriority priority;
    private Optional<LocalDate> startDate;
    private Optional<LocalDate> dueDate;

    @Min(0)
    @Max(100)
    private Integer progress;

    private Double sortOrder;

    @Size(max = 50)
    private List<Long> assigneeIds;

    @Size(max = 20)
    private List<Long> labelIds;

    @Size(max = 50)
    private List<Long> documentIds;

    /** 선행 작업 id 목록(같은 프로젝트, 순환 금지). 빈 목록이면 모두 뗍니다. */
    @Size(max = 50)
    private List<Long> predecessorIds;
}
