package com.teamboard.domain.meeting;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.meeting.dto.MyMeetingResponse;

import lombok.RequiredArgsConstructor;

/** 내 회의: 내가 참석자인 모든 프로젝트의 회차. 홈 화면용. */
@RestController
@RequiredArgsConstructor
public class MyMeetingController {

    private final MeetingService meetingService;

    @GetMapping("/api/v1/users/me/meetings")
    public List<MyMeetingResponse> myMeetings(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return meetingService.myMeetings(from, to);
    }
}
