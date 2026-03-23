package com.ruhjy.sse.notification.github;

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
public class GithubNotificationSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String[][] NOTIFICATIONS = {
            // type, title, repo, actor, message
            {"PR_REVIEW", "fix: 로그인 버그 수정 #42", "ruhjy/sse-project", "octocat", "변경사항을 승인했습니다"},
            {"PR_REVIEW", "feat: 결제 시스템 연동 #38", "ruhjy/payment-api", "devjane", "코멘트를 남겼습니다"},
            {"PR_MERGED", "refactor: 코드 정리 #55", "ruhjy/sse-project", "mergify-bot", "PR이 머지되었습니다"},
            {"PR_MERGED", "chore: 의존성 업데이트 #61", "ruhjy/backend-core", "dependabot", "PR이 머지되었습니다"},
            {"ISSUE_COMMENT", "배포 후 500 에러 발생 #120", "ruhjy/sse-project", "bugfinder", "재현 방법을 추가했습니다"},
            {"ISSUE_COMMENT", "다크모드 지원 요청 #89", "ruhjy/frontend-app", "userXYZ", "저도 이 기능이 필요합니다"},
            {"CI_SUCCESS", "main 브랜치 빌드 #245", "ruhjy/sse-project", "github-actions", "모든 체크가 통과했습니다"},
            {"CI_FAILURE", "feat/payment 브랜치 빌드 #246", "ruhjy/payment-api", "github-actions", "테스트 2개 실패"},
            {"MENTION", "코드 리뷰 요청 #42", "ruhjy/sse-project", "teamlead", "@ruhjy 이 부분 확인 부탁드립니다"},
            {"MENTION", "API 설계 토론 #15", "ruhjy/backend-core", "architect", "@ruhjy 의견 주세요"},
            {"PR_REVIEW", "feat: SSE 실시간 알림 #70", "ruhjy/sse-project", "reviewer99", "LGTM! 깔끔합니다"},
            {"CI_SUCCESS", "release/v2.1 빌드 #300", "ruhjy/backend-core", "github-actions", "빌드 성공, 배포 준비 완료"},
    };

    private int idCounter = 0;

    @GetMapping("/sse/notification/github")
    public SseEmitter github() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        scheduleNext(executor, emitter);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }

    private void scheduleNext(ScheduledExecutorService executor, SseEmitter emitter) {
        int delay = ThreadLocalRandom.current().nextInt(3, 11);
        executor.schedule(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                String[] n = NOTIFICATIONS[rng.nextInt(NOTIFICATIONS.length)];
                idCounter++;

                String json = String.format(
                        "{\"id\":\"gh-%03d\",\"type\":\"%s\",\"title\":\"%s\",\"repo\":\"%s\"," +
                                "\"actor\":\"%s\",\"message\":\"%s\",\"read\":false,\"timestamp\":\"%s\"}",
                        idCounter, n[0], n[1], n[2], n[3], n[4],
                        LocalDateTime.now().format(FORMATTER)
                );

                emitter.send(SseEmitter.event().name("github").data(json));
                scheduleNext(executor, emitter);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, delay, TimeUnit.SECONDS);
    }
}
