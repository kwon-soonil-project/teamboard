package com.teamboard.domain.milestone;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    Optional<Milestone> findByIdAndProjectId(Long id, Long projectId);

    @Query("select m from Milestone m where m.projectId = :projectId order by m.dueDate asc nulls last, m.id asc")
    List<Milestone> findAllByProject(@Param("projectId") Long projectId);

    @Query("""
            select m from Milestone m
            where m.projectId = :projectId and m.dueDate between :from and :to
            order by m.dueDate asc, m.id asc
            """)
    List<Milestone> findInRange(@Param("projectId") Long projectId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    boolean existsByIdAndProjectId(Long id, Long projectId);
}
