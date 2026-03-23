package com.ruhjy.sse.live.delivery;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RestController
public class DeliverySseController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    // 서울 시청 근처 시뮬레이션 경로 (음식점 → 목적지)
    private static final double RESTAURANT_LAT = 37.5700;
    private static final double RESTAURANT_LNG = 126.9820;
    private static final double DEST_LAT = 37.5600;
    private static final double DEST_LNG = 126.9750;

    // 경로 포인트 (음식점에서 목적지까지)
    private static final double[][] ROUTE = {
            {37.5700, 126.9820},
            {37.5695, 126.9815},
            {37.5690, 126.9810},
            {37.5685, 126.9805},
            {37.5680, 126.9800},
            {37.5675, 126.9795},
            {37.5670, 126.9790},
            {37.5665, 126.9785},
            {37.5660, 126.9780},
            {37.5655, 126.9775},
            {37.5650, 126.9770},
            {37.5645, 126.9765},
            {37.5640, 126.9760},
            {37.5635, 126.9755},
            {37.5630, 126.9752},
            {37.5625, 126.9750},
            {37.5620, 126.9750},
            {37.5615, 126.9750},
            {37.5610, 126.9750},
            {37.5600, 126.9750},
    };

    @GetMapping("/sse/live/delivery")
    public SseEmitter delivery() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        final int[] step = {0};
        final String[] status = {"ACCEPTED"};
        final List<String> statusHistory = new ArrayList<>();
        statusHistory.add(String.format("{\"status\":\"ACCEPTED\",\"time\":\"%s\"}", LocalTime.now().format(TIME_FORMAT)));

        executor.scheduleAtFixedRate(() -> {
            try {
                // 상태 진행
                if (step[0] == 2 && status[0].equals("ACCEPTED")) {
                    status[0] = "PICKED_UP";
                    statusHistory.add(String.format("{\"status\":\"PICKED_UP\",\"time\":\"%s\"}", LocalTime.now().format(TIME_FORMAT)));
                } else if (step[0] == 3 && status[0].equals("PICKED_UP")) {
                    status[0] = "DELIVERING";
                    statusHistory.add(String.format("{\"status\":\"DELIVERING\",\"time\":\"%s\"}", LocalTime.now().format(TIME_FORMAT)));
                }

                int routeIdx = Math.min(step[0], ROUTE.length - 1);
                double lat = ROUTE[routeIdx][0];
                double lng = ROUTE[routeIdx][1];

                int remainingSteps = ROUTE.length - 1 - routeIdx;
                int estimatedMinutes = remainingSteps; // 대략 1분/스텝

                // 경로 히스토리
                StringBuilder routeJson = new StringBuilder("[");
                for (int i = 0; i <= routeIdx; i++) {
                    if (i > 0) routeJson.append(",");
                    routeJson.append(String.format("{\"lat\":%.4f,\"lng\":%.4f}", ROUTE[i][0], ROUTE[i][1]));
                }
                routeJson.append("]");

                String historyJson = "[" + String.join(",", statusHistory) + "]";

                if (routeIdx >= ROUTE.length - 1 && !status[0].equals("DELIVERED")) {
                    status[0] = "DELIVERED";
                    statusHistory.add(String.format("{\"status\":\"DELIVERED\",\"time\":\"%s\"}", LocalTime.now().format(TIME_FORMAT)));
                    historyJson = "[" + String.join(",", statusHistory) + "]";
                }

                String json = String.format(
                        "{\"orderId\":\"ORD-20260323-001\",\"status\":\"%s\",\"rider\":\"김배달\"," +
                                "\"estimatedMinutes\":%d,\"currentLat\":%.4f,\"currentLng\":%.4f," +
                                "\"restaurantLat\":%.4f,\"restaurantLng\":%.4f," +
                                "\"destinationLat\":%.4f,\"destinationLng\":%.4f," +
                                "\"route\":%s,\"statusHistory\":%s}",
                        status[0], estimatedMinutes, lat, lng,
                        RESTAURANT_LAT, RESTAURANT_LNG,
                        DEST_LAT, DEST_LNG,
                        routeJson, historyJson
                );

                emitter.send(SseEmitter.event().name("delivery").data(json));

                if (status[0].equals("DELIVERED")) {
                    emitter.complete();
                    return;
                }

                step[0]++;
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
