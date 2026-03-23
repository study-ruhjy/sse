package com.ruhjy.sse.phase2;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 사용자별 SSE 연결 엔드포인트.
 *
 * 클라이언트가 userId를 파라미터로 전달하면,
 * 해당 userId에 대한 SseEmitter를 생성하고 SseConnectionManager에 등록한다.
 * 이후 서버에서 이 userId로 알림을 보내면 이 연결을 통해 전달된다.
 */
@RestController
public class NotificationSseController {

    private final SseConnectionManager connectionManager;

    public NotificationSseController(SseConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    /**
     * SSE 연결을 생성한다.
     * 타임아웃은 5분(300초)으로 설정. 타임아웃/에러/완료 시 자동으로 연결을 정리한다.
     */
    @GetMapping("/sse/notifications")
    public SseEmitter connect(@RequestParam String userId) {
        SseEmitter emitter = new SseEmitter(300_000L);

        // 연결 종료 시 manager에서 이 emitter만 제거하여 메모리 누수 방지
        // (같은 userId의 다른 연결은 유지)
        emitter.onCompletion(() -> connectionManager.remove(userId, emitter));
        emitter.onTimeout(() -> connectionManager.remove(userId, emitter));
        emitter.onError(e -> connectionManager.remove(userId, emitter));

        connectionManager.register(userId, emitter);
        return emitter;
    }
}
