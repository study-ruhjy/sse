package com.ruhjy.sse.monitoring.logviewer;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class LogViewerSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private static final String[] LOGGERS = {
            "c.r.sse.OrderService",
            "c.r.sse.UserService",
            "c.r.sse.PaymentService",
            "c.r.sse.AuthFilter",
            "c.r.sse.CacheManager",
            "o.s.w.s.DispatcherServlet",
            "o.a.c.h.Http11Processor",
    };

    private static final String[] THREADS = {
            "http-nio-8080-exec-1", "http-nio-8080-exec-2", "http-nio-8080-exec-3",
            "http-nio-8080-exec-4", "scheduling-1", "async-pool-1",
    };

    private static final String[][] MESSAGES = {
            // INFO messages (index 0)
            {
                    "주문 처리 완료 orderId=%d",
                    "사용자 로그인 성공 userId=%d",
                    "결제 승인 완료 paymentId=%d amount=₩%d",
                    "캐시 갱신 완료 key=product:%d ttl=300s",
                    "API 요청 처리 GET /api/products/%d 200 OK %dms",
                    "세션 생성 sessionId=sess_%d",
                    "상품 조회 productId=%d category=electronics",
                    "배송 상태 업데이트 orderId=%d status=SHIPPED",
            },
            // WARN messages (index 1)
            {
                    "응답 지연 감지 endpoint=/api/orders latency=%dms threshold=500ms",
                    "캐시 미스 발생 key=user:%d fallback=DB",
                    "재시도 요청 attempt=2/3 target=payment-gateway",
                    "커넥션 풀 사용량 높음 active=%d/20 idle=2",
                    "Rate limit 임박 remaining=%d/1000 window=60s",
                    "Deprecated API 호출 감지 endpoint=/api/v1/users client=mobile-app",
            },
            // ERROR messages (index 2)
            {
                    "결제 처리 실패 paymentId=%d reason=TIMEOUT",
                    "DB 커넥션 타임아웃 pool=HikariPool-1 timeout=%dms",
                    "외부 API 호출 실패 status=503 target=notification-service",
                    "인증 토큰 만료 userId=%d tokenExpiry=expired",
                    "NullPointerException at OrderService.java:%d",
            },
    };

    @GetMapping("/sse/monitoring/log")
    public SseEmitter log() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 불규칙 간격으로 로그 전송
        scheduleNext(executor, emitter);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }

    private void scheduleNext(ScheduledExecutorService executor, SseEmitter emitter) {
        int delayMs = ThreadLocalRandom.current().nextInt(300, 2000);

        executor.schedule(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();

                // INFO 70%, WARN 20%, ERROR 10%
                int roll = rng.nextInt(100);
                int levelIdx = roll < 70 ? 0 : roll < 90 ? 1 : 2;
                String level = levelIdx == 0 ? "INFO" : levelIdx == 1 ? "WARN" : "ERROR";

                String[] msgs = MESSAGES[levelIdx];
                String msgTemplate = msgs[rng.nextInt(msgs.length)];

                // 숫자 플레이스홀더를 랜덤 값으로 치환
                String message = msgTemplate;
                while (message.contains("%d")) {
                    message = message.replaceFirst("%d", String.valueOf(rng.nextInt(1, 99999)));
                }

                String json = String.format(
                        "{\"timestamp\":\"%s\",\"level\":\"%s\",\"logger\":\"%s\",\"message\":\"%s\",\"thread\":\"%s\"}",
                        LocalDateTime.now().format(FORMATTER),
                        level,
                        LOGGERS[rng.nextInt(LOGGERS.length)],
                        message,
                        THREADS[rng.nextInt(THREADS.length)]
                );

                emitter.send(SseEmitter.event().name("log").data(json));

                // 다음 로그 스케줄
                scheduleNext(executor, emitter);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }
}
