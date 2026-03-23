package com.ruhjy.sse.live.scoreboard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class ScoreboardSseController {

    private static final String[] HOME_PLAYERS = {"손흥민", "김민재", "이강인", "황희찬", "정우영"};
    private static final String[] AWAY_PLAYERS = {"사카", "살리바", "하베르츠", "라이스", "외데가르"};
    private static final String[] EVENT_TYPES = {"GOAL", "YELLOW_CARD", "RED_CARD", "SUBSTITUTION"};
    // 확률: 골 40%, 옐로 30%, 레드 5%, 교체 25%
    private static final int[] EVENT_WEIGHTS = {40, 30, 5, 25};

    @GetMapping("/sse/live/scoreboard")
    public SseEmitter scoreboard() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final int[] homeScore = {0};
        final int[] awayScore = {0};
        final int[] minute = {0};
        final String[] half = {"1st"};
        final List<String> events = new ArrayList<>();

        // 매 2초마다 경기 시간 1분 진행
        executor.scheduleAtFixedRate(() -> {
            try {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                minute[0]++;

                String eventJson = "null";

                if (minute[0] == 45) {
                    half[0] = "HT";
                    eventJson = "{\"type\":\"HALF_TIME\",\"team\":\"\",\"player\":\"\",\"minute\":45}";
                    events.add(eventJson);
                } else if (minute[0] == 46) {
                    half[0] = "2nd";
                } else if (minute[0] >= 90) {
                    eventJson = "{\"type\":\"FULL_TIME\",\"team\":\"\",\"player\":\"\",\"minute\":90}";
                    events.add(eventJson);

                    String eventsArray = "[" + String.join(",", events) + "]";
                    String json = String.format(
                            "{\"homeTeam\":\"토트넘\",\"awayTeam\":\"아스널\",\"homeScore\":%d,\"awayScore\":%d," +
                                    "\"minute\":%d,\"half\":\"FT\",\"event\":%s,\"events\":%s}",
                            homeScore[0], awayScore[0], 90, eventJson, eventsArray
                    );
                    emitter.send(SseEmitter.event().name("scoreboard").data(json));
                    emitter.complete();
                    return;
                } else if (minute[0] < 90 && !half[0].equals("HT")) {
                    // 이벤트 발생 확률 (분당 ~15%)
                    if (rng.nextInt(100) < 15) {
                        int roll = rng.nextInt(100);
                        int cumulative = 0;
                        int eventIdx = 0;
                        for (int i = 0; i < EVENT_WEIGHTS.length; i++) {
                            cumulative += EVENT_WEIGHTS[i];
                            if (roll < cumulative) { eventIdx = i; break; }
                        }
                        String type = EVENT_TYPES[eventIdx];
                        boolean isHome = rng.nextBoolean();
                        String team = isHome ? "HOME" : "AWAY";
                        String[] players = isHome ? HOME_PLAYERS : AWAY_PLAYERS;
                        String player = players[rng.nextInt(players.length)];

                        if (type.equals("GOAL")) {
                            if (isHome) homeScore[0]++; else awayScore[0]++;
                        }

                        eventJson = String.format(
                                "{\"type\":\"%s\",\"team\":\"%s\",\"player\":\"%s\",\"minute\":%d}",
                                type, team, player, minute[0]
                        );
                        events.add(eventJson);
                    }
                }

                String eventsArray = "[" + String.join(",", events) + "]";
                String json = String.format(
                        "{\"homeTeam\":\"토트넘\",\"awayTeam\":\"아스널\",\"homeScore\":%d,\"awayScore\":%d," +
                                "\"minute\":%d,\"half\":\"%s\",\"event\":%s,\"events\":%s}",
                        homeScore[0], awayScore[0], minute[0], half[0], eventJson, eventsArray
                );
                emitter.send(SseEmitter.event().name("scoreboard").data(json));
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
