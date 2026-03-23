package com.ruhjy.sse.progress.upload;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class UploadProgressSseController {

    private static final String[] STAGES = {"UPLOADING", "VALIDATING", "CONVERTING", "COMPLETE"};
    private static final String[] STAGE_TEXTS = {"업로드 중", "검증 중", "변환 중", "완료"};

    @GetMapping("/sse/progress/upload")
    public SseEmitter upload(@RequestParam(defaultValue = "video.mp4") String fileName) {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final int[] stageIdx = {0};
        final int[] percent = {0};

        executor.scheduleAtFixedRate(() -> {
            try {
                if (stageIdx[0] >= STAGES.length) {
                    emitter.complete();
                    return;
                }

                // 랜덤 실패 (5% 확률, CONVERTING 단계에서만)
                boolean failed = stageIdx[0] == 2 && percent[0] > 50
                        && ThreadLocalRandom.current().nextInt(100) < 3;

                if (failed) {
                    String json = String.format(
                            "{\"fileName\":\"%s\",\"stage\":\"FAILED\",\"stageText\":\"변환 실패\"," +
                                    "\"percent\":%d,\"speed\":\"0 MB/s\",\"estimatedSeconds\":0,\"status\":\"FAILED\"}",
                            fileName, percent[0]
                    );
                    emitter.send(SseEmitter.event().name("upload").data(json));
                    emitter.complete();
                    return;
                }

                double speed = 5 + ThreadLocalRandom.current().nextDouble() * 20;
                int remaining = (int) ((100 - percent[0]) / (speed * 2));

                String json = String.format(
                        "{\"fileName\":\"%s\",\"stage\":\"%s\",\"stageText\":\"%s\"," +
                                "\"percent\":%d,\"speed\":\"%.1f MB/s\",\"estimatedSeconds\":%d,\"status\":\"IN_PROGRESS\"}",
                        fileName, STAGES[stageIdx[0]], STAGE_TEXTS[stageIdx[0]],
                        percent[0], speed, remaining
                );
                emitter.send(SseEmitter.event().name("upload").data(json));

                // 진행률 증가
                percent[0] += ThreadLocalRandom.current().nextInt(5, 15);
                if (percent[0] >= 100) {
                    percent[0] = 0;
                    stageIdx[0]++;

                    // 마지막 단계(COMPLETE)는 100%로
                    if (stageIdx[0] >= STAGES.length - 1) {
                        stageIdx[0] = STAGES.length - 1;
                        percent[0] = 100;
                        String completeJson = String.format(
                                "{\"fileName\":\"%s\",\"stage\":\"COMPLETE\",\"stageText\":\"완료\"," +
                                        "\"percent\":100,\"speed\":\"0 MB/s\",\"estimatedSeconds\":0,\"status\":\"COMPLETE\"}",
                                fileName
                        );
                        emitter.send(SseEmitter.event().name("upload").data(completeJson));
                        emitter.complete();
                    }
                }
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 500, TimeUnit.MILLISECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }
}
