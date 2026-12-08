package com.teamboard.domain.team;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TeamRepository extends JpaRepository<Team, Long> {

    @Query("select t from Team t where t.id in (select m.teamId from TeamMember m where m.userId = :userId) order by t.name")
    List<Team> findAllByMember(Long userId);
}
