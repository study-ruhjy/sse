package com.ruhjy.sse.live.election;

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
public class ElectionSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final long TOTAL_VOTES = 15_000_000L;

    // 후보, 당, 실제 득표 비율(시뮬레이션용), 색상
    private static final Object[][] CANDIDATES = {
            {"김민주", "가당", 0.447, "#1E88E5"},
            {"박정의", "나당", 0.376, "#E53935"},
            {"이평화", "다당", 0.177, "#43A047"},
    };

    @GetMapping("/sse/live/election")
    public SseEmitter election() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final long[] counted = {0};
        final long[] votes = {0, 0, 0};

        executor.scheduleAtFixedRate(() -> {
            try {
                if (counted[0] >= TOTAL_VOTES) {
                    emitter.complete();
                    return;
                }

                ThreadLocalRandom rng = ThreadLocalRandom.current();

                // 한 번에 개표되는 표 수 (30만~80만)
                long batch = rng.nextLong(300_000, 800_000);
                counted[0] = Math.min(counted[0] + batch, TOTAL_VOTES);

                // 각 후보에게 비율 기반 + 약간의 랜덤으로 배분
                long remaining = counted[0] - (votes[0] + votes[1] + votes[2]);
                for (int i = 0; i < 3; i++) {
                    double ratio = (double) CANDIDATES[i][2];
                    double jitter = 1.0 + (rng.nextDouble() - 0.5) * 0.1; // ±5% 변동
                    long share = (long) (remaining * ratio * jitter);
                    votes[i] += share;
                    remaining -= share;
                }
                // 나머지 1위에게
                if (remaining > 0) votes[0] += remaining;

                double countRate = (counted[0] * 100.0) / TOTAL_VOTES;

                StringBuilder sb = new StringBuilder();
                sb.append(String.format(
                        "{\"totalVotes\":%d,\"counted\":%d,\"countRate\":%.1f,\"candidates\":[",
                        TOTAL_VOTES, counted[0], countRate
                ));

                long totalVoted = votes[0] + votes[1] + votes[2];
                for (int i = 0; i < 3; i++) {
                    if (i > 0) sb.append(",");
                    double rate = totalVoted > 0 ? (votes[i] * 100.0) / totalVoted : 0;
                    sb.append(String.format(
                            "{\"name\":\"%s\",\"party\":\"%s\",\"votes\":%d,\"rate\":%.1f,\"color\":\"%s\"}",
                            CANDIDATES[i][0], CANDIDATES[i][1], votes[i], rate, CANDIDATES[i][3]
                    ));
                }

                // 당선 확실 판정: 개표율 80% 이상 + 1위와 2위 차이 10%p 이상
                String winner = "";
                if (countRate >= 80 && totalVoted > 0) {
                    double rate0 = (votes[0] * 100.0) / totalVoted;
                    double rate1 = (votes[1] * 100.0) / totalVoted;
                    if (rate0 - rate1 >= 10) {
                        winner = (String) CANDIDATES[0][0];
                    }
                }

                sb.append(String.format("],\"winner\":\"%s\",\"timestamp\":\"%s\"}",
                        winner, LocalDateTime.now().format(FORMATTER)));

                emitter.send(SseEmitter.event().name("election").data(sb.toString()));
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
