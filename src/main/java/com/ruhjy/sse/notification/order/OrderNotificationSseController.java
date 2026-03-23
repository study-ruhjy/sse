package com.ruhjy.sse.notification.order;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

@RestController
public class OrderNotificationSseController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final String[] PRODUCTS = {
            "맥북 프로 14인치", "갤럭시 S25", "에어팟 프로", "닌텐도 스위치",
            "다이슨 청소기", "아이패드 에어", "소니 WH-1000XM5"
    };
    private static final String[] STATUSES = {"ORDERED", "PREPARING", "SHIPPING", "DELIVERED"};
    private static final String[] STATUS_TEXTS = {"주문 접수", "상품 준비 중", "배송 중", "배송 완료"};

    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();
    private final Map<String, Order> orders = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private int orderSeq = 0;

    @GetMapping("/sse/notification/order")
    public SseEmitter order() {
        SseEmitter emitter = new SseEmitter(60_000L);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));

        // 현재 주문 상태 전송
        if (!orders.isEmpty()) {
            try {
                emitter.send(SseEmitter.event().name("order-list").data(buildOrderList()));
            } catch (IOException ignored) {}
        }

        return emitter;
    }

    @PostMapping("/api/notification/order")
    public ResponseEntity<Map<String, String>> createOrder() {
        orderSeq++;
        String orderId = String.format("ORD-%03d", orderSeq);
        String product = PRODUCTS[ThreadLocalRandom.current().nextInt(PRODUCTS.length)];
        Order o = new Order(orderId, product);
        orders.put(orderId, o);

        // 5초 간격으로 상태 자동 진행
        scheduleStatusChange(orderId, 1);

        broadcast();
        return ResponseEntity.ok(Map.of("orderId", orderId, "product", product));
    }

    private void scheduleStatusChange(String orderId, int nextIdx) {
        if (nextIdx >= STATUSES.length) return;
        scheduler.schedule(() -> {
            Order o = orders.get(orderId);
            if (o == null) return;
            o.statusIndex = nextIdx;
            o.history.add(new StatusEntry(STATUSES[nextIdx], STATUS_TEXTS[nextIdx], LocalTime.now().format(TIME_FORMAT)));
            broadcast();
            scheduleStatusChange(orderId, nextIdx + 1);
        }, 5, TimeUnit.SECONDS);
    }

    private void broadcast() {
        String json = buildOrderList();
        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("order-list").data(json));
            } catch (IOException e) {
                dead.add(emitter);
            }
        }
        emitters.removeAll(dead);
    }

    private String buildOrderList() {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Order o : orders.values()) {
            if (!first) sb.append(",");
            first = false;
            sb.append(String.format(
                    "{\"orderId\":\"%s\",\"productName\":\"%s\",\"status\":\"%s\",\"statusText\":\"%s\",\"history\":[",
                    o.orderId, o.product, STATUSES[o.statusIndex], STATUS_TEXTS[o.statusIndex]
            ));
            for (int i = 0; i < o.history.size(); i++) {
                if (i > 0) sb.append(",");
                StatusEntry e = o.history.get(i);
                sb.append(String.format("{\"status\":\"%s\",\"text\":\"%s\",\"time\":\"%s\"}", e.status, e.text, e.time));
            }
            sb.append("]}");
        }
        sb.append("]");
        return sb.toString();
    }

    private static class Order {
        final String orderId;
        final String product;
        int statusIndex = 0;
        final List<StatusEntry> history = new ArrayList<>();

        Order(String orderId, String product) {
            this.orderId = orderId;
            this.product = product;
            history.add(new StatusEntry("ORDERED", "주문 접수", LocalTime.now().format(TIME_FORMAT)));
        }
    }

    private record StatusEntry(String status, String text, String time) {}
}
