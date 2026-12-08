package com.teamboard.domain.document.category;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamDocumentCategoryRepository extends JpaRepository<TeamDocumentCategory, Long> {

    List<TeamDocumentCategory> findByTeamId(Long teamId);

    Optional<TeamDocumentCategory> findByTeamIdAndCode(Long teamId, String code);
}
