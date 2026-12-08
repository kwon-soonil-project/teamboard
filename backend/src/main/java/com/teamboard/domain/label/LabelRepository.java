package com.teamboard.domain.label;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LabelRepository extends JpaRepository<Label, Long> {

    List<Label> findAllByProjectIdOrderByNameAsc(Long projectId);

    Optional<Label> findByIdAndProjectId(Long id, Long projectId);

    List<Label> findAllByProjectIdAndIdIn(Long projectId, Collection<Long> ids);

    boolean existsByProjectIdAndName(Long projectId, String name);

    boolean existsByProjectIdAndNameAndIdNot(Long projectId, String name, Long id);
}
