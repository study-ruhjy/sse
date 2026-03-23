package com.ruhjy.sse.monitoring.dashboard;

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
public class DashboardSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    // 서버별 기준값: [CPU%, MEM%, DISK%, netIn(MB/s), netOut(MB/s)]
    private static final double[][] SERVER_BASELINES = {
            {35, 60, 45, 100, 70},   // web-01
            {50, 72, 55, 120, 85},   // web-02
            {25, 45, 70, 30, 20},    // db-01
    };
    private static final String[] SERVER_IDS = {"web-01", "web-02", "db-01"};

    @GetMapping("/sse/monitoring/dashboard")
    public SseEmitter dashboard() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 연결별 독립 상태
        double[][] state = new double[3][5];
        for (int i = 0; i < 3; i++) {
            System.arraycopy(SERVER_BASELINES[i], 0, state[i], 0, 5);
        }
        final int[] tick = {0};

        executor.scheduleAtFixedRate(() -> {
            try {
                StringBuilder sb = new StringBuilder("[");
                ThreadLocalRandom rng = ThreadLocalRandom.current();

                for (int i = 0; i < 3; i++) {
                    double[] s = state[i];
                    double[] base = SERVER_BASELINES[i];

                    // CPU: 기준값 주변 변동, 가끔 스파이크
                    boolean spike = rng.nextInt(100) < 5; // 5% 확률 스파이크
                    s[0] = spike ? base[0] + rng.nextDouble(30, 50)
                            : base[0] + (rng.nextDouble() - 0.5) * 20;
                    s[0] = Math.max(5, Math.min(99, s[0]));

                    // Memory: 천천히 변동
                    s[1] = base[1] + (rng.nextDouble() - 0.5) * 10;
                    s[1] = Math.max(20, Math.min(95, s[1]));

                    // Disk: 거의 안 변함
                    s[2] = base[2] + (rng.nextDouble() - 0.5) * 2;
                    s[2] = Math.max(10, Math.min(95, s[2]));

                    // Network
                    s[3] = base[3] + (rng.nextDouble() - 0.5) * 60;
                    s[3] = Math.max(0, s[3]);
                    s[4] = base[4] + (rng.nextDouble() - 0.5) * 40;
                    s[4] = Math.max(0, s[4]);

                    String status = s[0] >= 80 ? "WARNING" : s[0] >= 90 ? "CRITICAL" : "NORMAL";

                    if (i > 0) sb.append(",");
                    sb.append(String.format(
                            "{\"serverId\":\"%s\",\"cpu\":%.1f,\"memory\":%.1f,\"disk\":%.1f," +
                                    "\"networkIn\":%.1f,\"networkOut\":%.1f,\"status\":\"%s\",\"timestamp\":\"%s\"}",
                            SERVER_IDS[i], s[0], s[1], s[2], s[3], s[4],
                            status, LocalDateTime.now().format(FORMATTER)
                    ));
                }
                sb.append("]");

                emitter.send(SseEmitter.event()
                        .name("dashboard")
                        .data(sb.toString()));
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 2, TimeUnit.SECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }
}
