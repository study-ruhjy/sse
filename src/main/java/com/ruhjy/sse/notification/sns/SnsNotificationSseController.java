package com.ruhjy.sse.notification.sns;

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
public class SnsNotificationSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String[] ACTORS = {"친구A", "친구B", "맛집탐험가", "여행러", "포토그래퍼", "운동왕", "고양이집사"};
    private static final String[] POSTS = {"제주도 여행 사진", "오늘의 커피", "운동 인증샷", "고양이 자랑", "맛집 후기", "일몰 사진"};
    private static final String[] COMMENTS = {
            "와 너무 예쁘다!", "나도 가고 싶어", "부럽다 ㅠㅠ", "대박", "최고!", "어디야 거기?", "같이 가자!"
    };
    private static final String[] TYPES = {"LIKE", "COMMENT", "FOLLOW", "MENTION"};
    // 확률: 좋아요 40%, 댓글 30%, 팔로우 15%, 멘션 15%
    private static final int[] WEIGHTS = {40, 30, 15, 15};

    @GetMapping("/sse/notification/sns")
    public SseEmitter sns() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        scheduleNext(executor, emitter);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }

    private void scheduleNext(ScheduledExecutorService executor, SseEmitter emitter) {
        int delay = ThreadLocalRandom.current().nextInt(1, 6);
        executor.schedule(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();

                int roll = rng.nextInt(100);
                int cumulative = 0;
                int typeIdx = 0;
                for (int i = 0; i < WEIGHTS.length; i++) {
                    cumulative += WEIGHTS[i];
                    if (roll < cumulative) { typeIdx = i; break; }
                }
                String type = TYPES[typeIdx];
                String actor = ACTORS[rng.nextInt(ACTORS.length)];
                String target = POSTS[rng.nextInt(POSTS.length)];
                String comment = type.equals("COMMENT") ? COMMENTS[rng.nextInt(COMMENTS.length)] : "";

                String json = String.format(
                        "{\"type\":\"%s\",\"actor\":\"%s\",\"target\":\"%s\",\"comment\":\"%s\",\"timestamp\":\"%s\"}",
                        type, actor, target, comment, LocalDateTime.now().format(FORMATTER)
                );

                emitter.send(SseEmitter.event().name("sns").data(json));
                scheduleNext(executor, emitter);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, delay, TimeUnit.SECONDS);
    }
}
