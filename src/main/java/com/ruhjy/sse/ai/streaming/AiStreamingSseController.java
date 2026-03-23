package com.ruhjy.sse.ai.streaming;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@RestController
public class AiStreamingSseController {

    private static final Map<String, String> RESPONSES = Map.of(
            "자기소개",
            "안녕하세요! 저는 AI 어시스턴트입니다. 다양한 질문에 답변하고, 코드를 작성하고, 문서를 요약하는 등 여러 가지 작업을 도와드릴 수 있습니다. 궁금한 점이 있으시면 편하게 물어보세요!",

            "코드",
            "Java에서 SSE를 구현하는 간단한 예제를 보여드리겠습니다.\n\n```java\n@GetMapping(\"/sse/stream\")\npublic SseEmitter stream() {\n    SseEmitter emitter = new SseEmitter();\n    executor.execute(() -> {\n        try {\n            emitter.send(\"Hello SSE!\");\n            emitter.complete();\n        } catch (IOException e) {\n            emitter.completeWithError(e);\n        }\n    });\n    return emitter;\n}\n```\n\n이 코드는 SSE 엔드포인트를 생성하고, 별도 스레드에서 메시지를 전송합니다. `SseEmitter`가 HTTP 연결을 유지하면서 서버에서 클라이언트로 데이터를 스트리밍합니다.",

            "sse",
            "SSE(Server-Sent Events)는 서버에서 클라이언트로 실시간 데이터를 전송하는 웹 기술입니다.\n\n**장점:**\n- HTTP 기반이라 구현이 간단합니다\n- 브라우저가 자동 재연결을 지원합니다\n- 방화벽/프록시 친화적입니다\n\n**단점:**\n- 단방향 통신만 가능합니다 (서버→클라이언트)\n- 텍스트 데이터만 전송 가능합니다\n- HTTP/1.1에서는 도메인당 연결 수 제한이 있습니다\n\n주식 시세, 알림, 로그 스트리밍, AI 응답 스트리밍 등에 널리 사용됩니다.",

            "spring",
            "Spring Boot에서 SSE를 사용하는 방법은 매우 간단합니다.\n\n1. `SseEmitter` 객체를 생성합니다\n2. 별도 스레드에서 `emitter.send()`로 데이터를 전송합니다\n3. 완료되면 `emitter.complete()`를 호출합니다\n\nSpring WebFlux를 사용하면 `Flux<ServerSentEvent>`로 더 리액티브하게 구현할 수도 있습니다. 하지만 학습 목적이라면 `SseEmitter`가 이해하기 더 쉽습니다."
    );

    private static final String DEFAULT_RESPONSE =
            "안녕하세요! 무엇이든 물어보세요. 저는 다양한 주제에 대해 답변할 수 있습니다.\n\n" +
                    "다음 키워드를 입력해보세요:\n" +
                    "- **자기소개** - AI 자기소개\n" +
                    "- **코드** - Java SSE 코드 예제\n" +
                    "- **sse** - SSE 기술 설명\n" +
                    "- **spring** - Spring Boot SSE 사용법";

    @GetMapping("/sse/ai/streaming")
    public SseEmitter streaming(@RequestParam(defaultValue = "") String prompt) {
        SseEmitter emitter = new SseEmitter(60_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        // prompt 키워드에 따라 응답 선택
        String response = DEFAULT_RESPONSE;
        String lowerPrompt = prompt.toLowerCase();
        for (Map.Entry<String, String> entry : RESPONSES.entrySet()) {
            if (lowerPrompt.contains(entry.getKey())) {
                response = entry.getValue();
                break;
            }
        }

        final char[] chars = response.toCharArray();
        final int[] idx = {0};

        // 30~80ms 간격으로 한 글자씩 전송
        executor.scheduleAtFixedRate(() -> {
            try {
                if (idx[0] >= chars.length) {
                    emitter.send(SseEmitter.event().name("token")
                            .data("{\"token\":\"\",\"done\":true}"));
                    emitter.complete();
                    return;
                }

                String token = String.valueOf(chars[idx[0]]);
                // JSON 이스케이프
                token = token.replace("\\", "\\\\")
                        .replace("\"", "\\\"")
                        .replace("\n", "\\n")
                        .replace("\t", "\\t");

                emitter.send(SseEmitter.event().name("token")
                        .data("{\"token\":\"" + token + "\",\"done\":false}"));
                idx[0]++;
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 500, ThreadLocalRandom.current().nextInt(30, 80), TimeUnit.MILLISECONDS);

        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);
        emitter.onError(e -> executor.shutdown());

        return emitter;
    }
}
