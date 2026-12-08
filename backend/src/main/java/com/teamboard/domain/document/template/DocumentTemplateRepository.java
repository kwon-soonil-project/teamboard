package com.teamboard.domain.document.template;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentTemplateRepository extends JpaRepository<DocumentTemplate, Long> {

    /** 기본 템플릿 + 이 프로젝트 템플릿 */
    @Query("select t from DocumentTemplate t where t.projectId is null or t.projectId = :projectId "
            + "order by case when t.projectId is null then 0 else 1 end, t.id")
    List<DocumentTemplate> findUsable(@Param("projectId") Long projectId);
}
