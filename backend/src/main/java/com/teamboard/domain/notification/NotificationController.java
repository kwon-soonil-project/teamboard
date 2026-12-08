package com.teamboard.domain.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.security.CurrentUser;

/** 내 알림함. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Page<NotificationResponse> list(@RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return service.list(CurrentUser.id(), unread, pageable);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount() {
        return new UnreadCountResponse(service.unreadCount(CurrentUser.id()));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@PathVariable Long id) {
        if (!service.markRead(CurrentUser.id(), id)) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public MarkAllReadResponse markAllRead() {
        return new MarkAllReadResponse(service.markAllRead(CurrentUser.id()));
    }

    public record UnreadCountResponse(long count) {
    }

    public record MarkAllReadResponse(int updated) {
    }
}
