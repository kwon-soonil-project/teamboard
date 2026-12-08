package com.teamboard.domain.user;

/** 로그인 수단. 1차에는 LOCAL(이메일)만 씁니다. */
public enum AuthProvider {
    LOCAL, GOOGLE, KAKAO, NAVER, GITHUB
}
