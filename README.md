# SSE Playground

SSE(Server-Sent Events) 학습용 사이드 프로젝트.
두 단계로 나눠서 SSE가 무엇인지, 실제로 어디에 쓸 수 있는지를 체험한다.

---

## SSE란?

서버가 클라이언트(브라우저)에게 **단방향으로 실시간 데이터를 푸시**하는 HTTP 기반 프로토콜.

- 클라이언트가 `EventSource`로 한 번 연결하면, 서버가 이벤트를 계속 보낼 수 있다
- HTTP/1.1 기반이라 특별한 프로토콜 없이 동작한다
- 연결이 끊기면 브라우저가 자동으로 재연결한다
- WebSocket과 달리 **서버 → 클라이언트 단방향**만 지원한다

```
[브라우저] ──GET /sse──▶ [서버]
           ◀── data: {"message": "hello"} ──
           ◀── data: {"message": "world"} ──
           ◀── ...계속...
```

---

## 기술 스택

- **Backend**: Spring Boot 3.5.12 + Java 21
- **Frontend**: 순수 HTML + JavaScript (프레임워크 없음)
- **Phase 2 추가 예정**: Redis (docker-compose)

---

## 프로젝트 구조

```
sse/
├── build.gradle
├── src/main/java/com/ruhjy/sse/
│   ├── SseApplication.java              # Spring Boot 메인 클래스
│   └── phase1/
│       └── ClockSseController.java      # SSE clock/counter 엔드포인트
├── src/main/resources/
│   ├── application.yaml
│   └── static/
│       └── phase1.html                  # SSE 클라이언트 테스트 페이지
└── src/test/java/com/ruhjy/sse/
    ├── SseApplicationTests.java
    └── phase1/
        └── ClockSseControllerTest.java  # 엔드포인트 통합 테스트
```

---

## 브랜치 구조

| 브랜치 | 설명 | 상태 |
|--------|------|------|
| `main` | 초기 프로젝트 설정 | 완료 |
| `phase1` | SSE 기본 동작 (clock/counter) | 완료 |
| `phase2` | 실용적 알림 시스템 + Redis Pub/Sub | 예정 |

---

## Phase 1: SSE 동작 원리 이해

### 목표
SSE의 연결/이벤트 수신/끊김/재연결 동작을 직접 확인한다.

### 구현 내용

**서버 (Spring Boot)**
- `GET /sse/clock` — 1초마다 현재 시각(HH:mm:ss)을 SSE 이벤트로 전송
- `GET /sse/counter` — 1초마다 1씩 증가하는 카운터를 SSE 이벤트로 전송
- `SseEmitter`(60초 타임아웃) + `ScheduledExecutorService`로 주기적 전송

**클라이언트 (HTML)**
- `EventSource` API로 SSE 연결
- Clock/Counter 카드 UI로 이벤트 실시간 표시
- 연결 상태(CONNECTING/OPEN/CLOSED) 배지 표시
- Connect/Disconnect 버튼으로 연결 제어

### 실행 방법
```bash
./gradlew bootRun
# 브라우저에서 http://localhost:8080/phase1.html 접속
```

### 확인할 것
- 브라우저 개발자 도구 Network 탭에서 SSE 연결이 어떻게 보이는지
- `text/event-stream` Content-Type 확인
- 서버를 내렸을 때 재연결 동작 확인
- 여러 탭을 열었을 때 각각 독립적으로 연결되는지 확인

---

## Phase 2: 실용적 알림 시스템 (예정)

### 목표
실제 서비스에서 SSE를 어떻게 쓰는지 체험한다.
"사용자 A에게 알림을 보내면, A의 브라우저에 실시간으로 표시"되는 시나리오.

### 구현 예정

1. **SSE 연결 관리** — 사용자별 SSE 연결, userId별 SseEmitter를 Map으로 관리
2. **알림 발송 API** — `POST /api/notifications`로 특정 사용자에게 알림 전송
3. **클라이언트** — userId 입력 후 SSE 연결, 알림 실시간 표시
4. **다중 인스턴스** — Redis Pub/Sub으로 서버 인스턴스 간 이벤트 브로드캐스트
