package com.ruhjy.sse.monitoring.stock;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class StockSseController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final Map<String, double[]> STOCKS = new LinkedHashMap<>();

    static {
        // 종목명, [초기가격, 고가, 저가, 거래량]
        STOCKS.put("삼성전자", new double[]{72500, 72500, 72500, 0});
        STOCKS.put("SK하이닉스", new double[]{185000, 185000, 185000, 0});
        STOCKS.put("카카오", new double[]{52300, 52300, 52300, 0});
        STOCKS.put("비트코인", new double[]{95000000, 95000000, 95000000, 0});
        STOCKS.put("이더리움", new double[]{5200000, 5200000, 5200000, 0});
    }

    @GetMapping("/sse/monitoring/stock")
    public SseEmitter stock() {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // 각 연결마다 독립된 상태를 가지도록 복사
        Map<String, double[]> state = new LinkedHashMap<>();
        STOCKS.forEach((name, vals) -> state.put(name, new double[]{vals[0], vals[1], vals[2], 0}));

        // 캔들 데이터를 위한 open 가격 저장 (5초 단위 캔들)
        Map<String, double[]> candle = new LinkedHashMap<>();
        state.forEach((name, vals) -> candle.put(name, new double[]{vals[0], vals[0], vals[0], vals[0], 0}));
        // [open, high, low, close, volume]

        final int[] tick = {0};

        executor.scheduleAtFixedRate(() -> {
            try {
                StringBuilder sb = new StringBuilder("[");
                boolean first = true;

                for (Map.Entry<String, double[]> entry : state.entrySet()) {
                    String symbol = entry.getKey();
                    double[] vals = entry.getValue();
                    double prevPrice = vals[0];

                    // ±0.1~2% 랜덤 변동
                    double changeRate = (ThreadLocalRandom.current().nextDouble() - 0.5) * 4.0; // -2% ~ +2%
                    double newPrice = prevPrice * (1 + changeRate / 100.0);

                    // 소수점 처리 (주식은 정수, 코인은 만원 단위)
                    if (symbol.equals("비트코인") || symbol.equals("이더리움")) {
                        newPrice = Math.round(newPrice / 1000.0) * 1000.0;
                    } else {
                        newPrice = Math.round(newPrice / 100.0) * 100.0;
                    }

                    double change = newPrice - STOCKS.get(symbol)[0];
                    double actualChangeRate = (change / STOCKS.get(symbol)[0]) * 100.0;

                    // 고가/저가 갱신
                    if (newPrice > vals[1]) vals[1] = newPrice;
                    if (newPrice < vals[2]) vals[2] = newPrice;
                    vals[3] += ThreadLocalRandom.current().nextInt(100, 5000);
                    vals[0] = newPrice;

                    // 캔들 업데이트
                    double[] c = candle.get(symbol);
                    c[3] = newPrice; // close
                    if (newPrice > c[1]) c[1] = newPrice; // high
                    if (newPrice < c[2]) c[2] = newPrice; // low
                    c[4] += ThreadLocalRandom.current().nextInt(100, 2000);

                    if (!first) sb.append(",");
                    first = false;

                    sb.append(String.format(
                            "{\"symbol\":\"%s\",\"price\":%.0f,\"change\":%.0f,\"changeRate\":%.2f," +
                                    "\"high\":%.0f,\"low\":%.0f,\"volume\":%.0f,\"timestamp\":\"%s\"",
                            symbol, newPrice, change, actualChangeRate,
                            vals[1], vals[2], vals[3],
                            LocalDateTime.now().format(FORMATTER)
                    ));

                    // 5초마다 캔들 완성 데이터 포함
                    if (tick[0] > 0 && tick[0] % 5 == 0) {
                        sb.append(String.format(
                                ",\"candle\":{\"open\":%.0f,\"high\":%.0f,\"low\":%.0f,\"close\":%.0f,\"volume\":%.0f}",
                                c[0], c[1], c[2], c[3], c[4]
                        ));
                    }
                    sb.append("}");
                }
                sb.append("]");

                // 5초마다 캔들 리셋
                if (tick[0] > 0 && tick[0] % 5 == 0) {
                    state.forEach((name, vals) -> {
                        double[] c = candle.get(name);
                        c[0] = vals[0]; // 새 캔들의 open = 현재 가격
                        c[1] = vals[0];
                        c[2] = vals[0];
                        c[3] = vals[0];
                        c[4] = 0;
                    });
                }

                tick[0]++;

                emitter.send(SseEmitter.event()
                        .name("stock")
                        .data(sb.toString()));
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
