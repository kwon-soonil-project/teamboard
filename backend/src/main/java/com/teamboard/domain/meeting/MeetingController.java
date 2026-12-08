package com.teamboard.domain.meeting;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.meeting.dto.MeetingCreateRequest;
import com.teamboard.domain.meeting.dto.MeetingDetailResponse;
import com.teamboard.domain.meeting.dto.MeetingMinutesRequest;
import com.teamboard.domain.meeting.dto.MeetingOccurrenceResponse;
import com.teamboard.domain.meeting.dto.MeetingRespondRequest;
import com.teamboard.domain.meeting.dto.MeetingUpdateRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 회의 API. 권한은 서비스에서 확인합니다 (열람 VIEWER, 등록·수정 EDITOR, 삭제 EDITOR 본인/MANAGER).
 * 회차는 occurrence(원래 시작 시각, 예: 2026-12-15T10:00:00) 로 가리킵니다.
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    /** 기간 안의 회차 목록 (반복 회의는 펼쳐서, 취소 회차 제외). */
    @GetMapping
    public List<MeetingOccurrenceResponse> list(
            @PathVariable long projectId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return meetingService.list(projectId, from, to);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeetingDetailResponse create(@PathVariable long projectId, @Valid @RequestBody MeetingCreateRequest req) {
        return meetingService.create(projectId, req);
    }

    @GetMapping("/{meetingId}")
    public MeetingDetailResponse get(
            @PathVariable long projectId, @PathVariable long meetingId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime occurrence) {
        return meetingService.get(projectId, meetingId, occurrence);
    }

    @PatchMapping("/{meetingId}")
    public MeetingDetailResponse update(
            @PathVariable long projectId, @PathVariable long meetingId,
            @RequestParam(required = false) EditScope scope,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime occurrence,
            @Valid @RequestBody MeetingUpdateRequest req) {
        return meetingService.update(projectId, meetingId, scope, occurrence, req);
    }

    @DeleteMapping("/{meetingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable long projectId, @PathVariable long meetingId,
            @RequestParam(required = false) EditScope scope,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime occurrence) {
        meetingService.delete(projectId, meetingId, scope, occurrence);
    }

    /** 내 참석 응답 (반복 회의는 반복 전체에 대한 응답). */
    @PutMapping("/{meetingId}/response")
    public MeetingDetailResponse respond(@PathVariable long projectId, @PathVariable long meetingId,
                                         @Valid @RequestBody MeetingRespondRequest req) {
        return meetingService.respond(projectId, meetingId, req.response());
    }

    /** 회의록 문서 연결/해제. 반복 회의는 occurrence 를 주면 그 회차에만 연결합니다. */
    @PutMapping("/{meetingId}/minutes")
    public MeetingDetailResponse linkMinutes(
            @PathVariable long projectId, @PathVariable long meetingId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime occurrence,
            @RequestBody MeetingMinutesRequest req) {
        return meetingService.linkMinutes(projectId, meetingId, occurrence, req.documentId());
    }

    /** 회의록 작성: 회의 정보로 채운 MEETING 문서를 만들고 연결합니다. 반복 회의는 occurrence 회차에 연결. */
    @PostMapping("/{meetingId}/minutes")
    @ResponseStatus(HttpStatus.CREATED)
    public MeetingDetailResponse createMinutes(
            @PathVariable long projectId, @PathVariable long meetingId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime occurrence) {
        return meetingService.createMinutes(projectId, meetingId, occurrence);
    }
}
