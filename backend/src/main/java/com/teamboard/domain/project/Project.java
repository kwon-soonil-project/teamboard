package com.teamboard.domain.project;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "projects")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Project extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProjectStatus status;

    /** 보관하기 직전 상태. 보관을 풀 때 이 상태로 돌아갑니다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "status_before_archive", length = 20)
    private ProjectStatus statusBeforeArchive;

    /** 휴지통에 넣은 시각. null이면 휴지통이 아님. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private Long deletedBy;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    public Project(Long teamId, String name, String description, LocalDate startDate, LocalDate endDate,
            Long createdBy) {
        this.teamId = teamId;
        this.name = name;
        this.description = description;
        this.status = ProjectStatus.PLANNING;
        this.startDate = startDate;
        this.endDate = endDate;
        this.createdBy = createdBy;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeDescription(String description) {
        this.description = description;
    }

    /** 상태 변경. ARCHIVED로 바꾸면 보관, ARCHIVED에서 다른 상태로 바꾸면 보관 해제입니다. */
    public void changeStatus(ProjectStatus status) {
        if (status == ProjectStatus.ARCHIVED) {
            archive();
            return;
        }
        this.status = status;
        this.statusBeforeArchive = null;
    }

    public boolean isArchived() {
        return status == ProjectStatus.ARCHIVED;
    }

    public boolean isTrashed() {
        return deletedAt != null;
    }

    public void archive() {
        if (!isArchived()) {
            this.statusBeforeArchive = status;
            this.status = ProjectStatus.ARCHIVED;
        }
    }

    /** 보관 해제. 보관 전 상태로 돌아갑니다(모르면 진행 중). */
    public void unarchive() {
        if (isArchived()) {
            this.status = statusBeforeArchive != null ? statusBeforeArchive : ProjectStatus.IN_PROGRESS;
            this.statusBeforeArchive = null;
        }
    }

    public void moveToTrash(Long userId, LocalDateTime now) {
        this.deletedAt = now;
        this.deletedBy = userId;
    }

    public void restoreFromTrash() {
        this.deletedAt = null;
        this.deletedBy = null;
    }

    public void changePeriod(LocalDate startDate, LocalDate endDate) {
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
