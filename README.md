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
- **Phase 2**: Redis (docker-compose) + Spring Data Redis

---

## 프로젝트 구조

```
sse/
├── build.gradle
├── docker-compose.yml                       # Redis
├── src/main/java/com/ruhjy/sse/
│   ├── SseApplication.java                  # Spring Boot 메인 클래스
│   ├── phase1/
│   │   └── ClockSseController.java          # SSE clock/counter 엔드포인트
│   └── phase2/
│       ├── Notification.java                # 알림 데이터 record
│       ├── SseConnectionManager.java        # userId별 SseEmitter 관리
│       ├── NotificationSseController.java   # SSE 연결 엔드포인트
│       ├── NotificationController.java      # 알림 발송 REST API
│       ├── RedisNotificationBroadcaster.java # Redis Pub/Sub 브로드캐스트
│       └── RedisConfig.java                 # Redis 설정
├── src/main/resources/
│   ├── application.yaml
│   └── static/
│       ├── phase1.html                      # Phase 1 테스트 페이지
│       └── phase2.html                      # Phase 2 알림 시스템 페이지
└── src/test/java/com/ruhjy/sse/
    ├── SseApplicationTests.java
    ├── phase1/
    │   └── ClockSseControllerTest.java
    └── phase2/
        ├── SseConnectionManagerTest.java
        └── NotificationControllerTest.java
```

---

## 브랜치 구조

| 브랜치 | 설명 | 상태 |
|--------|------|------|
| `main` | 초기 프로젝트 설정 | 완료 |
| `phase1` | SSE 기본 동작 (clock/counter) | 완료 |
| `phase2` | 실용적 알림 시스템 + Redis Pub/Sub | 완료 |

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

## Phase 2: 실용적 알림 시스템

### 목표
실제 서비스에서 SSE를 어떻게 쓰는지 체험한다.
"사용자 A에게 알림을 보내면, A의 브라우저에 실시간으로 표시"되는 시나리오.

### 구현 내용

**SSE 연결 관리**
- `GET /sse/notifications?userId={userId}` — 사용자별 SSE 연결
- `SseConnectionManager`가 userId별 `SseEmitter`를 `ConcurrentHashMap`으로 관리
- 타임아웃(5분)/에러 시 자동 정리

**알림 발송 API**
- `POST /api/notifications` — 특정 사용자에게 알림 전송
  ```json
  {
    "userId": "user-1",
    "title": "새 알림",
    "message": "알림 내용"
  }
  ```

**Redis Pub/Sub (다중 인스턴스)**
- `RedisNotificationBroadcaster`가 알림을 Redis 채널에 발행
- 모든 인스턴스가 채널을 구독하여 해당 userId의 SSE 연결로 전달
- 8080에서 보낸 알림이 8081에 연결된 사용자에게도 도착

**클라이언트 (HTML)**
- userId 입력 후 SSE 연결, 알림 수신 목록 표시
- 알림 발송 폼으로 REST API 호출

### 실행 방법
```bash
# Redis 시작
docker-compose up -d

# 인스턴스 1 (8080)
./gradlew bootRun

# 인스턴스 2 (8081) — 다중 인스턴스 테스트 시
SERVER_PORT=8081 ./gradlew bootRun

# 브라우저에서 http://localhost:8080/phase2.html 접속
```

### 확인할 것
- 사용자 A의 브라우저에만 알림이 가는지 (사용자 B에겐 안 가는지)
- 서버 인스턴스가 다를 때 Redis Pub/Sub으로 전달되는지
- 연결이 끊겼다 복구됐을 때 동작 확인
