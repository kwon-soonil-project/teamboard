package com.teamboard.domain.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 내 알림함.
 * <p>
 * TODO(로그인 PR 합친 뒤): 사용자 id 는 CurrentUser.id() 로, 404 는 공통 ApiException 으로 바꿉니다.
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Page<NotificationResponse> list(Authentication auth,
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return service.list(userId(auth), unread, pageable);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(Authentication auth) {
        return new UnreadCountResponse(service.unreadCount(userId(auth)));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markRead(Authentication auth, @PathVariable Long id) {
        if (!service.markRead(userId(auth), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND");
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public MarkAllReadResponse markAllRead(Authentication auth) {
        return new MarkAllReadResponse(service.markAllRead(userId(auth)));
    }

    /** 로그인 기능의 JWT subject 가 users.id 이므로 Authentication 이름이 사용자 id 입니다. */
    private static Long userId(Authentication auth) {
        try {
            return Long.valueOf(auth.getName());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    public record UnreadCountResponse(long count) {
    }

    public record MarkAllReadResponse(int updated) {
    }
}
