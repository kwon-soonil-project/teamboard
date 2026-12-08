package com.teamboard.domain.user;

/** 사용자 공개 정보. 다른 기능에서 작성자·담당자 표시에 그대로 써도 됩니다. */
public record UserResponse(Long id, String email, String name, String profileImageUrl,
        AccountType accountType) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getName(), user.getProfileImageUrl(),
                user.getAccountType());
    }
}
