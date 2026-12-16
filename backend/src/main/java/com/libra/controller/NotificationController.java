package com.libra.controller;

import com.libra.dto.NotificationResponse;
import com.libra.security.LibraUserPrincipal;
import com.libra.service.NotificationService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes student-scoped derived library notifications for due-soon loans, overdue items,
 * and ready reservations.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    public ResponseEntity<List<NotificationResponse>> myNotifications(
            @AuthenticationPrincipal LibraUserPrincipal principal) {
        return ResponseEntity.ok(notificationService.getNotificationsForStudent(principal.getId()));
    }
}
