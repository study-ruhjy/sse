package com.ruhjy.sse.live.auction;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

@RestController
public class AuctionSseController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String[] BOT_NAMES = {"collector99", "vintage_fan", "guitar_lover", "artDealer", "bidKing"};

    // 공유 경매 상태
    private final String itemName = "빈티지 기타";
    private final String itemDescription = "1965년산 펜더 스트라토캐스터";
    private volatile int currentPrice = 50_000;
    private final int startPrice = 50_000;
    private volatile String currentBidder = "";
    private volatile int bidCount = 0;
    private volatile int remainingSeconds = 300; // 5분
    private volatile String auctionStatus = "ACTIVE";
    private final List<String> historyEntries = Collections.synchronizedList(new ArrayList<>());

    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();

    private ScheduledExecutorService timerExecutor;
    private ScheduledExecutorService botExecutor;
    private volatile boolean started = false;

    private synchronized void ensureStarted() {
        if (started) return;
        started = true;

        timerExecutor = Executors.newSingleThreadScheduledExecutor();
        botExecutor = Executors.newSingleThreadScheduledExecutor();

        // 타이머: 매 1초
        timerExecutor.scheduleAtFixedRate(() -> {
            if (remainingSeconds <= 0) {
                auctionStatus = "ENDED";
                broadcast();
                timerExecutor.shutdown();
                botExecutor.shutdown();
                return;
            }
            remainingSeconds--;
            broadcast();
        }, 1, 1, TimeUnit.SECONDS);

        // 봇 입찰: 5~15초 간격
        scheduleBotBid();
    }

    private void scheduleBotBid() {
        if (auctionStatus.equals("ENDED")) return;
        int delay = ThreadLocalRandom.current().nextInt(5, 16);
        botExecutor.schedule(() -> {
            if (auctionStatus.equals("ENDED")) return;
            String bot = BOT_NAMES[ThreadLocalRandom.current().nextInt(BOT_NAMES.length)];
            int increment = ThreadLocalRandom.current().nextInt(1, 6) * 5000; // 5000~25000
            placeBid(bot, currentPrice + increment);
            scheduleBotBid();
        }, delay, TimeUnit.SECONDS);
    }

    @GetMapping("/sse/live/auction")
    public SseEmitter auction() {
        ensureStarted();
        SseEmitter emitter = new SseEmitter(60_000L);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));

        // 즉시 현재 상태 전송
        try {
            emitter.send(SseEmitter.event().name("auction").data(buildJson()));
        } catch (IOException e) {
            emitters.remove(emitter);
        }

        return emitter;
    }

    @PostMapping("/api/live/auction/bid")
    public ResponseEntity<Map<String, Object>> bid(@RequestBody Map<String, Object> body) {
        ensureStarted();
        String bidder = (String) body.get("bidder");
        int amount = ((Number) body.get("amount")).intValue();

        Map<String, Object> result = new HashMap<>();
        if (auctionStatus.equals("ENDED")) {
            result.put("success", false);
            result.put("message", "경매가 종료되었습니다");
            return ResponseEntity.ok(result);
        }
        if (amount <= currentPrice) {
            result.put("success", false);
            result.put("message", "현재가보다 높은 금액을 입력하세요");
            return ResponseEntity.ok(result);
        }

        placeBid(bidder, amount);
        result.put("success", true);
        result.put("message", "입찰 성공");
        return ResponseEntity.ok(result);
    }

    private synchronized void placeBid(String bidder, int amount) {
        if (auctionStatus.equals("ENDED")) return;
        currentPrice = amount;
        currentBidder = bidder;
        bidCount++;

        String entry = String.format(
                "{\"bidder\":\"%s\",\"amount\":%d,\"time\":\"%s\"}",
                bidder, amount, LocalTime.now().format(TIME_FORMAT)
        );
        historyEntries.add(0, entry); // 최신이 앞
        if (historyEntries.size() > 20) {
            historyEntries.remove(historyEntries.size() - 1);
        }

        // 입찰 시 시간 연장 (남은 시간 10초 미만이면 +15초)
        if (remainingSeconds < 10) {
            remainingSeconds += 15;
        }

        broadcast();
    }

    private void broadcast() {
        String json = buildJson();
        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("auction").data(json));
            } catch (IOException e) {
                dead.add(emitter);
            }
        }
        emitters.removeAll(dead);
    }

    private String buildJson() {
        String historyJson = "[" + String.join(",", historyEntries) + "]";
        return String.format(
                "{\"itemName\":\"%s\",\"itemDescription\":\"%s\",\"currentPrice\":%d,\"startPrice\":%d," +
                        "\"bidder\":\"%s\",\"bidCount\":%d,\"remainingSeconds\":%d,\"status\":\"%s\",\"history\":%s}",
                itemName, itemDescription, currentPrice, startPrice,
                currentBidder, bidCount, remainingSeconds, auctionStatus, historyJson
        );
    }
}
