package com.teamboard.global.realtime.presence;

/** 클라이언트가 /app/projects/{id}/presence 로 보내는 동작. */
public enum PresenceAction {
    /** 프로젝트 화면에 들어옴 (또는 보고 있는 문서가 바뀜) */
    ENTER,
    /** 프로젝트 화면에서 나감 */
    LEAVE
}
