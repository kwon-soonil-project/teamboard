package com.teamboard.domain.notification;

import java.util.List;

/** 저장된 알림을 커밋 뒤에 실시간으로 보내기 위한 내부 이벤트. */
record NotificationsCreatedEvent(List<Delivery> deliveries) {

    record Delivery(Long userId, NotificationResponse notification) {
    }
}
