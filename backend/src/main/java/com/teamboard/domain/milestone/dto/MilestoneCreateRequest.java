package com.teamboard.domain.milestone.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MilestoneCreateRequest(
        @NotBlank @Size(max = 100) String name,
        String description,
        LocalDate dueDate) {
}
