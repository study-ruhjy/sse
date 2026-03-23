package com.ruhjy.sse.phase2;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void sseConnectionReturnsEventStream() throws Exception {
        // SSE 엔드포인트는 비동기 스트림을 반환한다. asyncStarted()로 SSE 연결이 정상 수립됨을 검증한다.
        mockMvc.perform(get("/sse/notifications").param("userId", "sse-test-user"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted());
    }

    @Test
    void postNotificationReturnsOk() throws Exception {
        Notification notification = new Notification("user-1", "테스트", "테스트 메시지");
        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notification)))
                .andExpect(status().isOk());
    }
}
