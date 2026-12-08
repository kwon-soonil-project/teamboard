package com.teamboard.domain.user;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    /** 활성 사용자를 찾고, 없으면 USER_NOT_FOUND. 다른 기능에서도 써도 됩니다. */
    public User getActiveUser(Long userId) {
        return userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }

    @Transactional
    public User updateProfile(Long userId, UpdateMeRequest request) {
        User user = getActiveUser(userId);
        String name = request.name() == null ? null : request.name().strip();
        user.updateProfile(name, request.profileImageUrl());
        return user;
    }
}
