package com.ruhjy.sse.phase2;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.assertj.core.api.Assertions.assertThat;

class SseConnectionManagerTest {

    private SseConnectionManager manager;

    @BeforeEach
    void setUp() {
        manager = new SseConnectionManager();
    }

    @Test
    void registerAndRemoveEmitter() {
        SseEmitter emitter = new SseEmitter();
        manager.register("user-1", emitter);
        assertThat(manager.get("user-1")).containsExactly(emitter);

        manager.remove("user-1", emitter);
        assertThat(manager.get("user-1")).isNull();
    }

    @Test
    void multipleEmittersPerUser() {
        SseEmitter emitter1 = new SseEmitter();
        SseEmitter emitter2 = new SseEmitter();
        manager.register("user-1", emitter1);
        manager.register("user-1", emitter2);
        assertThat(manager.get("user-1")).containsExactly(emitter1, emitter2);

        // 하나만 제거해도 다른 하나는 유지
        manager.remove("user-1", emitter1);
        assertThat(manager.get("user-1")).containsExactly(emitter2);
    }

    @Test
    void getReturnsNullForUnknownUser() {
        assertThat(manager.get("unknown")).isNull();
    }
}
