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
        assertThat(manager.get("user-1")).isEqualTo(emitter);

        manager.remove("user-1");
        assertThat(manager.get("user-1")).isNull();
    }

    @Test
    void getReturnsNullForUnknownUser() {
        assertThat(manager.get("unknown")).isNull();
    }
}
