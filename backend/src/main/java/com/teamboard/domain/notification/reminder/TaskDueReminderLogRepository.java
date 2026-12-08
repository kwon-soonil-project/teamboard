package com.teamboard.domain.notification.reminder;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TaskDueReminderLogRepository extends JpaRepository<TaskDueReminderLog, Long> {

    boolean existsByTaskIdAndDueDate(Long taskId, LocalDate dueDate);

    @Modifying
    @Query("delete from TaskDueReminderLog l where l.dueDate < :before")
    int deleteOlderThan(@Param("before") LocalDate before);
}
