package com.ruhjy.sse.phase2;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * userId별 SseEmitter를 관리한다.
 *
 * 같은 userId로 여러 브라우저/탭에서 연결할 수 있으므로,
 * userId 하나에 여러 개의 SseEmitter를 리스트로 관리한다.
 *
 * - register(): 새 SSE 연결 추가
 * - remove(): 특정 연결 제거 (타임아웃/에러/완료 시 호출)
 * - send(): 해당 userId의 모든 연결에 알림 전송
 */
@Component
public class SseConnectionManager {

    // userId → 여러 개의 SseEmitter (같은 유저가 여러 탭/브라우저에서 연결 가능)
    private final ConcurrentMap<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    /**
     * userId에 대한 SseEmitter를 추가한다.
     * 같은 userId로 여러 번 연결해도 모두 유지된다.
     */
    public void register(String userId, SseEmitter emitter) {
        emitters.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(emitter);
    }

    /** 특정 userId의 특정 emitter를 제거한다. */
    public void remove(String userId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(userId);
        if (list != null) {
            list.remove(emitter);
            // 리스트가 비었으면 Map에서도 제거
            if (list.isEmpty()) {
                emitters.remove(userId);
            }
        }
    }

    /** userId의 emitter 리스트를 조회한다. 없으면 null. */
    public List<SseEmitter> get(String userId) {
        return emitters.get(userId);
    }

    /**
     * 특정 userId의 모든 연결에 알림을 SSE 이벤트로 전송한다.
     * 연결이 없으면 무시하고, 전송 실패한 연결은 제거한다.
     */
    public void send(String userId, Notification notification) {
        List<SseEmitter> list = emitters.get(userId);
        if (list == null) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name("notification")
                        .data(notification));
            } catch (IOException e) {
                list.remove(emitter);
            }
        }
    }
}
