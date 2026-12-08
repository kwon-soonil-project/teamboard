package com.teamboard.domain.milestone.dto;

import java.time.LocalDate;
import java.util.Optional;

import com.teamboard.domain.milestone.MilestoneStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 마일스톤 부분 수정. 필드가 없으면 그대로, Optional 필드에 null을 보내면 비웁니다. (TaskUpdateRequest 참고) */
@Getter
@Setter
public class MilestoneUpdateRequest {

    @NotNull
    private Long version;

    @Size(max = 100)
    @Pattern(regexp = "(?s).*\\S.*", message = "이름을 입력해 주세요.")
    private String name;

    private Optional<String> description;
    private Optional<LocalDate> dueDate;
    private MilestoneStatus status;
}
