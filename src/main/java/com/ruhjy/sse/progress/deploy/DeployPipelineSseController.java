package com.ruhjy.sse.progress.deploy;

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
public class DeployPipelineSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String[] STAGE_NAMES = {
            "소스 체크아웃", "빌드", "단위 테스트", "Docker 이미지 빌드", "배포", "헬스체크"
    };
    // 각 단계가 걸리는 시간 (초 단위, 최소~최대)
    private static final int[][] STAGE_DURATIONS = {
            {2, 4},   // 소스 체크아웃
            {8, 15},  // 빌드
            {6, 12},  // 단위 테스트
            {5, 10},  // Docker 이미지 빌드
            {3, 6},   // 배포
            {2, 5},   // 헬스체크
    };

    private static final String[][] STAGE_LOGS = {
            {"Cloning repository...", "Fetching branches...", "Checkout complete."},
            {"Resolving dependencies...", "Compiling sources...", "Compiling 128 source files...", "Build successful."},
            {"Running test 1/50...", "Running test 15/50...", "Running test 30/50...", "Running test 50/50...", "All 50 tests passed."},
            {"Building image...", "Layer 1/5: base image", "Layer 3/5: dependencies", "Layer 5/5: application", "Image built: app:latest"},
            {"Pushing to registry...", "Updating deployment...", "Rolling update in progress...", "Deployment complete."},
            {"Checking /health endpoint...", "Waiting for healthy response...", "Health check passed: 200 OK"},
    };

    @GetMapping("/sse/progress/deploy")
    public SseEmitter deploy() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final int[] currentStage = {0};
        final int[] stageElapsed = {0};
        final int[] stageDuration = {ThreadLocalRandom.current().nextInt(
                STAGE_DURATIONS[0][0], STAGE_DURATIONS[0][1] + 1)};
        final int[] logIdx = {0};
        final int[] stageDurations = new int[STAGE_NAMES.length]; // 완료된 단계 소요시간
        final String startedAt = LocalDateTime.now().format(FORMATTER);

        executor.scheduleAtFixedRate(() -> {
            try {
                if (currentStage[0] >= STAGE_NAMES.length) {
                    emitter.complete();
                    return;
                }

                stageElapsed[0]++;

                // 로그 메시지 선택
                String[] logs = STAGE_LOGS[currentStage[0]];
                double progress = (double) stageElapsed[0] / stageDuration[0];
                int li = Math.min((int) (progress * logs.length), logs.length - 1);
                String logMsg = logs[li];

                // 단계 진행 완료?
                boolean stageComplete = stageElapsed[0] >= stageDuration[0];

                StringBuilder sb = new StringBuilder("{\"pipelineId\":\"deploy-001\",\"stages\":[");
                for (int i = 0; i < STAGE_NAMES.length; i++) {
                    if (i > 0) sb.append(",");
                    String status;
                    String duration;
                    String log = "";

                    if (i < currentStage[0]) {
                        status = "COMPLETED";
                        duration = String.valueOf(stageDurations[i]);
                    } else if (i == currentStage[0]) {
                        if (stageComplete) {
                            status = "COMPLETED";
                            stageDurations[i] = stageElapsed[0];
                            duration = String.valueOf(stageElapsed[0]);
                            log = logs[logs.length - 1];
                        } else {
                            status = "RUNNING";
                            duration = "null";
                            log = logMsg;
                        }
                    } else {
                        status = "PENDING";
                        duration = "null";
                    }

                    sb.append(String.format(
                            "{\"name\":\"%s\",\"status\":\"%s\",\"duration\":%s,\"log\":\"%s\"}",
                            STAGE_NAMES[i], status, duration, log
                    ));
                }

                String overallStatus = currentStage[0] >= STAGE_NAMES.length - 1 && stageComplete
                        ? "COMPLETED" : "RUNNING";

                sb.append(String.format("],\"overallStatus\":\"%s\",\"startedAt\":\"%s\"}",
                        overallStatus, startedAt));

                emitter.send(SseEmitter.event().name("deploy").data(sb.toString()));

                if (stageComplete) {
                    currentStage[0]++;
                    stageElapsed[0] = 0;
                    logIdx[0] = 0;
                    if (currentStage[0] < STAGE_NAMES.length) {
                        stageDuration[0] = ThreadLocalRandom.current().nextInt(
                                STAGE_DURATIONS[currentStage[0]][0],
                                STAGE_DURATIONS[currentStage[0]][1] + 1);
                    } else {
                        emitter.complete();
                    }
                }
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
