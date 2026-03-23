package com.ruhjy.sse.progress.batch;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class BatchProgressSseController {

    private static final int TOTAL_ITEMS = 10000;
    private static final String[] SAMPLE_ITEMS = {
            "user_%d@example.com", "order_%d", "product_%d", "transaction_%d", "session_%d"
    };

    @GetMapping("/sse/progress/batch")
    public SseEmitter batch() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final int[] processed = {0};
        final int[] success = {0};
        final int[] fail = {0};
        final long[] startTime = {System.currentTimeMillis()};

        executor.scheduleAtFixedRate(() -> {
            try {
                if (processed[0] >= TOTAL_ITEMS) {
                    String json = buildJson(processed[0], success[0], fail[0], startTime[0], "COMPLETE", "완료");
                    emitter.send(SseEmitter.event().name("batch").data(json));
                    emitter.complete();
                    return;
                }

                ThreadLocalRandom rng = ThreadLocalRandom.current();
                int batch = rng.nextInt(20, 45); // 초당 ~30건
                batch = Math.min(batch, TOTAL_ITEMS - processed[0]);

                for (int i = 0; i < batch; i++) {
                    // 1~2% 실패
                    if (rng.nextInt(100) < 2) {
                        fail[0]++;
                    } else {
                        success[0]++;
                    }
                    processed[0]++;
                }

                String template = SAMPLE_ITEMS[rng.nextInt(SAMPLE_ITEMS.length)];
                String currentItem = String.format(template, processed[0]);

                String json = buildJson(processed[0], success[0], fail[0], startTime[0], "RUNNING", currentItem);
                emitter.send(SseEmitter.event().name("batch").data(json));
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 1, TimeUnit.SECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }

    private String buildJson(int processed, int success, int fail, long startTime,
                             String status, String currentItem) {
        long elapsed = (System.currentTimeMillis() - startTime) / 1000;
        double rate = elapsed > 0 ? (double) processed / elapsed : 0;
        long estimatedTotal = rate > 0 ? (long) (TOTAL_ITEMS / rate) : 0;
        double percent = (processed * 100.0) / TOTAL_ITEMS;

        return String.format(
                "{\"jobName\":\"회원 데이터 마이그레이션\",\"totalItems\":%d,\"processedItems\":%d," +
                        "\"successCount\":%d,\"failCount\":%d,\"percent\":%.1f," +
                        "\"currentItem\":\"%s\",\"elapsedSeconds\":%d," +
                        "\"estimatedTotalSeconds\":%d,\"itemsPerSecond\":%.1f,\"status\":\"%s\"}",
                TOTAL_ITEMS, processed, success, fail, percent,
                currentItem, elapsed, estimatedTotal, rate, status
        );
    }
}
