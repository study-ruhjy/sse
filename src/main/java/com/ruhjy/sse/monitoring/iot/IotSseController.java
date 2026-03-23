package com.ruhjy.sse.monitoring.iot;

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
public class IotSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    // sensorId, sensorName, baseTemp, baseHumidity
    private static final Object[][] SENSORS = {
            {"living-room", "거실", 24.0, 55.0},
            {"bedroom", "침실", 22.0, 50.0},
            {"outdoor", "외부", 15.0, 65.0},
    };

    @GetMapping("/sse/monitoring/iot")
    public SseEmitter iot() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 각 연결마다 독립 상태
        double[][] state = new double[3][2]; // [temp, humidity]
        for (int i = 0; i < 3; i++) {
            state[i][0] = (double) SENSORS[i][2];
            state[i][1] = (double) SENSORS[i][3];
        }

        executor.scheduleAtFixedRate(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                StringBuilder sb = new StringBuilder("[");

                for (int i = 0; i < 3; i++) {
                    double baseTemp = (double) SENSORS[i][2];
                    double baseHumidity = (double) SENSORS[i][3];

                    // ±0.5°C 변동 (기준값 주변)
                    state[i][0] += (rng.nextDouble() - 0.5) * 1.0;
                    // 기준값에서 너무 벗어나지 않도록
                    if (Math.abs(state[i][0] - baseTemp) > 5) {
                        state[i][0] = baseTemp + (rng.nextDouble() - 0.5) * 2;
                    }

                    // 습도 변동
                    state[i][1] += (rng.nextDouble() - 0.5) * 2.0;
                    if (Math.abs(state[i][1] - baseHumidity) > 10) {
                        state[i][1] = baseHumidity + (rng.nextDouble() - 0.5) * 4;
                    }
                    state[i][1] = Math.max(20, Math.min(90, state[i][1]));

                    if (i > 0) sb.append(",");
                    sb.append(String.format(
                            "{\"sensorId\":\"%s\",\"sensorName\":\"%s\",\"temperature\":%.1f,\"humidity\":%.1f,\"timestamp\":\"%s\"}",
                            SENSORS[i][0], SENSORS[i][1],
                            state[i][0], state[i][1],
                            LocalDateTime.now().format(FORMATTER)
                    ));
                }
                sb.append("]");

                emitter.send(SseEmitter.event().name("iot").data(sb.toString()));
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 3, TimeUnit.SECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }
}
