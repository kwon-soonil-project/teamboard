package com.teamboard.domain.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** PATCH /users/me. null 인 항목은 바꾸지 않고, profileImageUrl 을 빈 문자열로 보내면 지웁니다. */
public record UpdateMeRequest(
        @Size(min = 1, max = 50, message = "이름은 1~50자로 입력해 주세요.")
        @Pattern(regexp = ".*\\S.*", message = "이름을 입력해 주세요.")
        String name,
        @Size(max = 500, message = "이미지 주소가 너무 깁니다.")
        String profileImageUrl) {
}
