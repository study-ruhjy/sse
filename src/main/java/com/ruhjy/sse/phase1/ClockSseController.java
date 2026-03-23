package com.ruhjy.sse.phase1;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * SSE Phase 1 컨트롤러.
 *
 * SSE(Server-Sent Events)의 기본 동작을 확인하기 위한 두 개의 엔드포인트를 제공한다.
 * - /sse/clock  : 1초마다 현재 시각을 전송
 * - /sse/counter: 1초마다 1씩 증가하는 숫자를 전송
 *
 * 각 엔드포인트는 SseEmitter를 반환하여 HTTP 응답을 열어둔 채로 유지하고,
 * 별도 스레드(ScheduledExecutorService)에서 주기적으로 이벤트를 전송한다.
 */
@RestController
@RequestMapping("/sse")
public class ClockSseController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * 1초마다 현재 시각(HH:mm:ss)을 SSE 이벤트로 전송한다.
     *
     * 동작 흐름:
     * 1. SseEmitter 생성 (60초 타임아웃 — 60초 후 연결 종료, 브라우저가 자동 재연결)
     * 2. 별도 스레드에서 1초 간격으로 현재 시각을 이벤트로 전송
     * 3. 연결 종료/타임아웃/에러 시 스레드를 정리하여 메모리 누수 방지
     */
    @GetMapping("/clock")
    public SseEmitter clock() {
        // 60초 후 타임아웃으로 연결이 끊기면, 브라우저 EventSource가 자동 재연결한다
        SseEmitter emitter = new SseEmitter(60_000L);

        // 톰캣 요청 스레드를 점유하지 않도록 별도 스레드에서 이벤트를 전송한다
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 0초 후 시작, 1초 간격으로 반복 실행
        executor.scheduleAtFixedRate(() -> {
            try {
                String now = LocalTime.now().format(TIME_FORMAT);
                // name("clock") — 클라이언트에서 addEventListener("clock", ...)로 수신
                emitter.send(SseEmitter.event()
                        .name("clock")
                        .data(now));
            } catch (IOException e) {
                // 브라우저가 연결을 끊었거나 네트워크 에러 발생 시
                emitter.completeWithError(e);
            }
        }, 0, 1, TimeUnit.SECONDS);

        // 연결이 어떤 이유로든 끝나면 스레드를 정리한다 (안 하면 좀비 스레드가 쌓임)
        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        // Spring이 이 emitter를 HTTP 응답(Content-Type: text/event-stream)으로 연결한다
        return emitter;
    }

    /**
     * 1초마다 1씩 증가하는 카운터를 SSE 이벤트로 전송한다.
     *
     * clock 엔드포인트와 구조는 동일하며, 전송하는 데이터만 다르다.
     * 재연결 시 카운터는 1부터 다시 시작한다 (새 emitter가 생성되므로).
     */
    @GetMapping("/counter")
    public SseEmitter counter() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 람다 안에서 값을 변경하려면 지역변수를 직접 쓸 수 없어서 배열로 감싼다
        // (Java에서 람다가 캡처하는 지역변수는 effectively final이어야 하므로)
        final int[] count = {0};

        executor.scheduleAtFixedRate(() -> {
            try {
                // ++count[0]: 먼저 1 증가시킨 후 그 값을 전송 (1, 2, 3, ...)
                emitter.send(SseEmitter.event()
                        .name("counter")
                        .data(++count[0]));
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 1, TimeUnit.SECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }
}
