package com.ruhjy.sse.phase2;

/**
 * 알림 데이터.
 * Redis Pub/Sub을 통해 JSON으로 직렬화/역직렬화된다.
 */
public record Notification(
        String userId,
        String title,
        String message
) {}
