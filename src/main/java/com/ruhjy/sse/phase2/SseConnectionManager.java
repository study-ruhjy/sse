package com.ruhjy.sse.phase2;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * userId별 SseEmitter를 관리한다.
 *
 * - register(): 새 SSE 연결 등록
 * - remove(): 연결 해제 (타임아웃/에러/완료 시 호출)
 * - send(): 특정 userId에게 알림 전송
 * - get(): 테스트용 조회
 */
@Component
public class SseConnectionManager {

    private final ConcurrentMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    /**
     * userId에 대한 SseEmitter를 등록한다.
     * 이미 연결이 있으면 기존 연결을 완료하고 새 연결로 교체한다.
     */
    public void register(String userId, SseEmitter emitter) {
        SseEmitter existing = emitters.put(userId, emitter);
        if (existing != null) {
            existing.complete();
        }
    }

    /** userId의 SseEmitter를 제거한다. */
    public void remove(String userId) {
        emitters.remove(userId);
    }

    /** userId의 SseEmitter를 조회한다. 없으면 null. */
    public SseEmitter get(String userId) {
        return emitters.get(userId);
    }

    /**
     * 특정 userId에게 알림을 SSE 이벤트로 전송한다.
     * 연결이 없으면 무시하고, 전송 실패 시 연결을 제거한다.
     */
    public void send(String userId, Notification notification) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.send(SseEmitter.event()
                    .name("notification")
                    .data(notification));
        } catch (IOException e) {
            emitters.remove(userId);
        }
    }
}
