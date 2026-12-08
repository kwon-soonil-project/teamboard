package com.teamboard.domain.notification.push;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    Optional<PushSubscription> findByEndpointHash(String endpointHash);

    List<PushSubscription> findAllByUserId(Long userId);

    @Transactional
    long deleteByEndpointHash(String endpointHash);

    @Transactional
    long deleteByEndpointHashAndUserId(String endpointHash, Long userId);
}
