package com.teamboard.domain.meeting;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** 회의 테스트용 사용자 3명·팀·프로젝트를 DB 에 직접 만듭니다 (FK 를 맞추기 위함). */
record MeetingFixture(long projectId, long me, long other, long outsider) {

    static MeetingFixture create(JdbcTemplate jdbc) {
        long me = user(jdbc, "나");
        long other = user(jdbc, "동료");
        long outsider = user(jdbc, "외부인");
        jdbc.update("insert into teams (name, owner_id, created_at, updated_at) values ('팀', ?, now(6), now(6))", me);
        long teamId = lastId(jdbc);
        jdbc.update("""
                insert into projects (team_id, name, status, created_by, created_at, updated_at)
                values (?, '프로젝트', 'IN_PROGRESS', ?, now(6), now(6))""", teamId, me);
        return new MeetingFixture(lastId(jdbc), me, other, outsider);
    }

    static void loginAs(long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(String.valueOf(userId), null, java.util.List.of()));
    }

    private static long user(JdbcTemplate jdbc, String name) {
        jdbc.update("""
                insert into users (email, name, status, created_at, updated_at)
                values (?, ?, 'ACTIVE', now(6), now(6))""", UUID.randomUUID() + "@test.local", name);
        return lastId(jdbc);
    }

    private static long lastId(JdbcTemplate jdbc) {
        return jdbc.queryForObject("select last_insert_id()", Long.class);
    }
}
