package com.ruhjy.sse.notification.slack;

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
public class SlackNotificationSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String[] CHANNELS = {"#general", "#dev", "#random"};
    private static final String[] SENDERS = {"김개발", "이디자인", "박기획", "최서버", "정프론트"};

    private static final String[][] MESSAGES = {
            // #general
            {
                    "오늘 점심 뭐 먹을까요?",
                    "회의실 B 예약했습니다 3시에 봐요",
                    "내일 재택근무합니다",
                    "배포 완료했습니다!",
                    "이번 주 금요일 회식 참석 가능하신 분?",
            },
            // #dev
            {
                    "PR 리뷰 부탁드립니다 #42",
                    "dev 서버 재시작했습니다",
                    "Redis 커넥션 풀 설정 변경했어요",
                    "테스트 커버리지 85% 달성!",
                    "핫픽스 나갑니다 잠시만요",
                    "API 문서 업데이트했습니다",
            },
            // #random
            {
                    "ㅋㅋㅋㅋ 이거 봤어요?",
                    "오늘 날씨 진짜 좋다",
                    "새로 나온 카페 가봤는데 괜찮아요",
                    "주말에 등산 갈 사람?",
                    "넷플릭스 추천 좀요",
            },
    };

    @GetMapping("/sse/notification/slack")
    public SseEmitter slack() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        scheduleNext(executor, emitter);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }

    private void scheduleNext(ScheduledExecutorService executor, SseEmitter emitter) {
        int delay = ThreadLocalRandom.current().nextInt(2, 9);
        executor.schedule(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                int chIdx = rng.nextInt(CHANNELS.length);
                String channel = CHANNELS[chIdx];
                String sender = SENDERS[rng.nextInt(SENDERS.length)];
                String[] msgs = MESSAGES[chIdx];
                String message = msgs[rng.nextInt(msgs.length)];

                String json = String.format(
                        "{\"channel\":\"%s\",\"sender\":\"%s\",\"message\":\"%s\",\"timestamp\":\"%s\"}",
                        channel, sender, message, LocalDateTime.now().format(FORMATTER)
                );

                emitter.send(SseEmitter.event().name("slack").data(json));
                scheduleNext(executor, emitter);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, delay, TimeUnit.SECONDS);
    }
}
