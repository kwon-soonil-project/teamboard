package com.teamboard.domain.team;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.user.User;
import com.teamboard.domain.user.UserRepository;

@Component
@Transactional(readOnly = true)
class JpaUserLookup implements UserLookup {

    private final UserRepository userRepository;

    JpaUserLookup(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Map<Long, UserSummary> findAll(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds.stream().distinct().toList()).stream()
                .map(JpaUserLookup::toSummary)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    @Override
    public Optional<UserSummary> find(Long userId) {
        return userRepository.findById(userId).map(JpaUserLookup::toSummary);
    }

    @Override
    public Optional<UserSummary> findByEmail(String email) {
        return userRepository.findByEmail(email.strip().toLowerCase()).map(JpaUserLookup::toSummary);
    }

    private static UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getName(), user.getEmail(), user.getAccountType());
    }
}
