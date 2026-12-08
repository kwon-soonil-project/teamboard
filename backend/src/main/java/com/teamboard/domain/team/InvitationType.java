package com.teamboard.domain.team;

public enum InvitationType {
    /** 특정 이메일로 보낸 초대. 그 이메일로 가입한 사용자만 수락할 수 있습니다. */
    EMAIL,
    /** 공유용 링크. 링크를 가진 로그인 사용자 누구나, max_uses까지 수락할 수 있습니다. */
    LINK
}
