package com.ruhjy.sse.phase2;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 알림 발송 REST API.
 *
 * POST /api/notifications로 알림을 보내면
 * Redis Pub/Sub을 통해 모든 서버 인스턴스에 브로드캐스트되고,
 * 해당 userId로 SSE 연결된 클라이언트에게 전달된다.
 */
@RestController
@RequestMapping("/api")
public class NotificationController {

    private final RedisNotificationBroadcaster broadcaster;

    public NotificationController(RedisNotificationBroadcaster broadcaster) {
        this.broadcaster = broadcaster;
    }

    @PostMapping("/notifications")
    public void send(@RequestBody Notification notification) {
        broadcaster.publish(notification);
    }
}
