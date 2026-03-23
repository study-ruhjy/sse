# SSE 실습 예제 전체 설계

> 학습 목적: mock 데이터로 SSE의 다양한 실제 사용 사례를 직접 구현해본다.
> 나중에 데이터 소스만 교체하면 실제 서비스로 전환 가능한 구조.

## 공통 사항

- **기술 스택**: Spring Boot 3.5.12, Java 21, 순수 HTML + JS (프레임워크 없음)
- **브랜치**: 하나의 브랜치에서 전부 구현
- **패키지 구조**: 주제별 그룹 (`monitoring/stock/`, `live/scoreboard/` 등)
- **데이터**: 전부 mock (랜덤 생성, 시뮬레이션)
- **HTML**: 각 예제마다 독립 페이지 (`monitoring-stock.html`, `live-scoreboard.html` 등)
- **SSE 타임아웃**: 60초 (브라우저 자동 재연결)
- **홈 화면**: `index.html` — 모든 예제를 주제별로 카드 형태로 나열, 클릭 시 해당 페이지로 이동

## 홈 화면 (index.html)

- **URL**: `http://localhost:8080/`
- **레이아웃**: 주제별 섹션으로 구분된 카드 그리드
  - 각 섹션: 제목 (실시간 데이터 모니터링, 라이브 업데이트, ...)
  - 각 카드: 예제 이름 + 한 줄 설명 + 아이콘 → 클릭 시 해당 HTML로 이동
- **기존 Phase 1, Phase 2도 포함** (clock/counter, 알림 시스템)

## 패키지 구조

```
com.ruhjy.sse/
├── phase1/                    # 기존 clock/counter
├── phase2/                    # 기존 알림 시스템
├── monitoring/
│   ├── stock/                 # 주식/코인 시세
│   ├── dashboard/             # 서버 모니터링 대시보드
│   ├── logviewer/             # 로그 뷰어
│   └── iot/                   # IoT 센서 데이터
├── live/
│   ├── scoreboard/            # 스포츠 중계
│   ├── election/              # 선거 개표
│   ├── auction/               # 경매
│   └── delivery/              # 배달 추적
├── notification/
│   ├── github/                # GitHub 알림
│   ├── slack/                 # Slack 알림
│   ├── order/                 # 쇼핑몰 주문 상태
│   └── sns/                   # SNS 알림
├── ai/
│   └── streaming/             # AI/LLM 스트리밍
└── progress/
    ├── upload/                # 파일 변환 진행률
    ├── batch/                 # 배치 작업
    └── deploy/                # 배포 파이프라인
```

## HTML 파일 목록 (src/main/resources/static/)

```
monitoring-stock.html
monitoring-dashboard.html
monitoring-logviewer.html
monitoring-iot.html
live-scoreboard.html
live-election.html
live-auction.html
live-delivery.html
notification-github.html
notification-slack.html
notification-order.html
notification-sns.html
ai-streaming.html
progress-upload.html
progress-batch.html
progress-deploy.html
```

---

# 1. 실시간 데이터 모니터링

## 1-1. 주식/코인 시세

### 백엔드
- **엔드포인트**: `GET /sse/monitoring/stock`
- **데이터**: 종목 5개 (삼성전자, SK하이닉스, 카카오, 비트코인, 이더리움)
- **전송 주기**: 1초
- **전송 데이터** (JSON):
  ```json
  {
    "symbol": "삼성전자",
    "price": 72500,
    "change": 1500,
    "changeRate": 2.11,
    "high": 73000,
    "low": 71000,
    "volume": 1234567,
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **시뮬레이션**: 초기 가격 설정 후 매초 ±0.1~2% 랜덤 변동. 고가/저가/거래량도 갱신.

### 프론트엔드
- **차트 라이브러리**: TradingView Lightweight Charts (CDN)
- **레이아웃**:
  - 상단: 종목 탭 (클릭하면 차트 전환)
  - 중단: 캔들스틱 차트 (실시간 업데이트)
  - 하단: 종목 리스트 테이블 (종목명, 현재가, 등락률, 거래량)
- **색상**: 상승 빨간색, 하락 파란색 (한국식)
- **차트**: 새 데이터가 오면 캔들 실시간 업데이트

---

## 1-2. 서버 모니터링 대시보드

### 백엔드
- **엔드포인트**: `GET /sse/monitoring/dashboard`
- **데이터**: 서버 3대 (web-01, web-02, db-01)
- **전송 주기**: 2초
- **전송 데이터** (JSON):
  ```json
  {
    "serverId": "web-01",
    "cpu": 45.2,
    "memory": 67.8,
    "disk": 55.0,
    "networkIn": 125.5,
    "networkOut": 89.3,
    "status": "NORMAL",
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **시뮬레이션**: CPU/메모리는 기준값 주변으로 변동. 가끔 스파이크(80%+) 발생.

### 프론트엔드
- **차트 라이브러리**: Chart.js (CDN)
- **레이아웃**: Grafana 스타일
  - 서버별 카드 3개 (가로 배치)
  - 각 카드에 CPU/메모리 게이지 + 라인 차트 (최근 60초)
  - 네트워크 I/O 라인 차트
- **경고**: CPU 80% 이상이면 카드 테두리 빨간색, 상태 "WARNING"

---

## 1-3. 로그 뷰어

### 백엔드
- **엔드포인트**: `GET /sse/monitoring/log`
- **전송 주기**: 0.3~2초 랜덤 간격 (실제 로그처럼 불규칙)
- **전송 데이터** (JSON):
  ```json
  {
    "timestamp": "2026-03-23 14:30:05.123",
    "level": "INFO",
    "logger": "c.r.sse.OrderService",
    "message": "주문 처리 완료 orderId=12345",
    "thread": "http-nio-8080-exec-3"
  }
  ```
- **시뮬레이션**: 미리 정의된 로그 메시지 풀에서 랜덤 선택. INFO 70%, WARN 20%, ERROR 10% 비율.

### 프론트엔드
- **레이아웃**: 터미널 스타일 (검은 배경, 모노스페이스 폰트)
  - 상단: 필터 버튼 (ALL / INFO / WARN / ERROR)
  - 본문: 로그 라인이 아래로 쌓임
  - 자동 스크롤 (새 로그가 오면 맨 아래로)
  - 최대 500줄 유지 (넘으면 위에서 삭제)
- **색상**: INFO 흰색, WARN 노란색, ERROR 빨간색
- **필터**: 버튼 클릭 시 해당 레벨만 표시 (CSS display 토글)

---

## 1-4. IoT 센서 데이터

### 백엔드
- **엔드포인트**: `GET /sse/monitoring/iot`
- **데이터**: 센서 3개 (거실, 침실, 외부)
- **전송 주기**: 3초
- **전송 데이터** (JSON):
  ```json
  {
    "sensorId": "living-room",
    "sensorName": "거실",
    "temperature": 24.5,
    "humidity": 55.2,
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **시뮬레이션**: 기준값(거실 24°C, 침실 22°C, 외부 15°C) 주변 ±0.5°C 변동. 습도도 유사.

### 프론트엔드
- **차트 라이브러리**: Chart.js (CDN)
- **레이아웃**:
  - 센서별 카드 3개
  - 각 카드: 현재 온도/습도 큰 숫자 + 미니 라인 차트 (최근 30개 데이터)
  - 온도 30°C 초과 시 빨간색 경고, 10°C 미만 시 파란색 경고
- **게이지**: CSS로 원형 게이지 표현 (라이브러리 없이)

---

# 2. 라이브 업데이트

## 2-1. 스포츠 중계 (축구 스코어보드)

### 백엔드
- **엔드포인트**: `GET /sse/live/scoreboard`
- **전송 주기**: 5~30초 랜덤 (경기 이벤트 발생 시)
- **전송 데이터** (JSON):
  ```json
  {
    "homeTeam": "토트넘",
    "awayTeam": "아스널",
    "homeScore": 2,
    "awayScore": 1,
    "minute": 67,
    "half": "2nd",
    "event": {
      "type": "GOAL",
      "team": "HOME",
      "player": "손흥민",
      "minute": 67
    }
  }
  ```
- **이벤트 타입**: GOAL, YELLOW_CARD, RED_CARD, SUBSTITUTION, HALF_TIME, FULL_TIME
- **시뮬레이션**: 경기 시간이 0분~90분까지 진행. 랜덤으로 이벤트 발생.

### 프론트엔드
- **레이아웃**:
  - 상단: 스코어보드 (팀명, 점수, 현재 시간)
  - 하단: 이벤트 타임라인 (⚽ 골, 🟨 옐로카드 등 아이콘 + 시간 + 선수명)
- **애니메이션**: 골 발생 시 점수 깜빡임 효과

---

## 2-2. 선거 개표

### 백엔드
- **엔드포인트**: `GET /sse/live/election`
- **전송 주기**: 3초
- **전송 데이터** (JSON):
  ```json
  {
    "totalVotes": 15000000,
    "counted": 8500000,
    "countRate": 56.7,
    "candidates": [
      {"name": "후보 A", "party": "가당", "votes": 3800000, "rate": 44.7, "color": "#1E88E5"},
      {"name": "후보 B", "party": "나당", "votes": 3200000, "rate": 37.6, "color": "#E53935"},
      {"name": "후보 C", "party": "다당", "votes": 1500000, "rate": 17.6, "color": "#43A047"}
    ],
    "timestamp": "2026-03-23T21:30:00"
  }
  ```
- **시뮬레이션**: 개표율이 0%→100%까지 점진적으로 증가. 후보별 득표수 랜덤 증가.

### 프론트엔드
- **레이아웃**: 방송사 개표방 스타일
  - 상단: 개표율 프로그레스 바
  - 중단: 후보별 가로 막대 그래프 (실시간 늘어남)
  - 하단: 후보별 득표수/득표율 테이블
- **당선 확정**: 개표율 80% 이상 + 2위와 10%p 이상 차이 시 "당선 확실" 표시

---

## 2-3. 경매

### 백엔드
- **엔드포인트**: `GET /sse/live/auction`
- **REST 엔드포인트**: `POST /api/live/auction/bid` (입찰하기)
  ```json
  { "bidder": "사용자명", "amount": 150000 }
  ```
- **전송 주기**: 이벤트 발생 시 즉시 + 1초마다 남은 시간 갱신
- **전송 데이터** (JSON):
  ```json
  {
    "itemName": "빈티지 기타",
    "itemDescription": "1965년산 펜더 스트라토캐스터",
    "currentPrice": 150000,
    "startPrice": 50000,
    "bidder": "guitar_lover",
    "bidCount": 12,
    "remainingSeconds": 245,
    "status": "ACTIVE",
    "history": [
      {"bidder": "guitar_lover", "amount": 150000, "time": "14:30:05"},
      {"bidder": "collector99", "amount": 140000, "time": "14:29:50"}
    ]
  }
  ```
- **시뮬레이션**: 자동 입찰 봇이 5~15초 간격으로 입찰. 사용자도 직접 입찰 가능. 5분 타이머.

### 프론트엔드
- **레이아웃**:
  - 상단: 상품 정보 + 현재가 (큰 글자)
  - 중단: 남은 시간 카운트다운 + 입찰 버튼/입력창
  - 하단: 입찰 내역 리스트 (최신순)
- **효과**: 새 입찰 시 가격 하이라이트 + 남은 시간 10초 미만이면 빨간색 깜빡임

---

## 2-4. 배달 추적

### 백엔드
- **엔드포인트**: `GET /sse/live/delivery`
- **전송 주기**: 2초
- **전송 데이터** (JSON):
  ```json
  {
    "orderId": "ORD-20260323-001",
    "status": "DELIVERING",
    "rider": "김배달",
    "estimatedMinutes": 12,
    "currentLat": 37.5665,
    "currentLng": 126.9780,
    "restaurantLat": 37.5700,
    "restaurantLng": 126.9820,
    "destinationLat": 37.5600,
    "destinationLng": 126.9750,
    "route": [
      {"lat": 37.5695, "lng": 126.9810},
      {"lat": 37.5680, "lng": 126.9800},
      {"lat": 37.5665, "lng": 126.9780}
    ],
    "statusHistory": [
      {"status": "ACCEPTED", "time": "14:10:00"},
      {"status": "PICKED_UP", "time": "14:20:00"},
      {"status": "DELIVERING", "time": "14:22:00"}
    ]
  }
  ```
- **시뮬레이션**: 미리 정의한 경로를 따라 좌표가 이동. 음식점→목적지 직선 경로를 10~20개 포인트로 분할.
- **상태 변화**: ACCEPTED → PICKED_UP → DELIVERING → DELIVERED

### 프론트엔드
- **지도**: Leaflet.js (CDN) + OpenStreetMap 타일 (무료, API 키 불필요)
- **레이아웃**:
  - 좌측: 지도 (라이더 마커가 이동, 음식점/목적지 마커 고정, 경로선 표시)
  - 우측: 주문 정보 카드 (상태, 예상 도착 시간, 상태 히스토리 타임라인)
- **마커**: 🏪 음식점, 🏠 목적지, 🛵 라이더 (이동)

---

# 3. 실시간 알림/피드

## 3-1. GitHub 알림

### 백엔드
- **엔드포인트**: `GET /sse/notification/github`
- **전송 주기**: 3~10초 랜덤
- **전송 데이터** (JSON):
  ```json
  {
    "id": "gh-001",
    "type": "PR_REVIEW",
    "title": "fix: 로그인 버그 수정",
    "repo": "ruhjy/sse-project",
    "actor": "octocat",
    "actorAvatar": "https://github.com/identicons/octocat.png",
    "message": "변경사항을 승인했습니다",
    "url": "#",
    "read": false,
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **알림 타입**: PR_REVIEW, PR_MERGED, ISSUE_COMMENT, CI_SUCCESS, CI_FAILURE, MENTION
- **시뮬레이션**: 미리 정의된 알림 풀에서 랜덤 선택

### 프론트엔드
- **레이아웃**: GitHub Notifications 페이지 스타일
  - 상단: 읽지 않은 알림 수 배지
  - 본문: 알림 리스트 (아바타, 타입 아이콘, 제목, 시간)
  - 클릭하면 read 상태로 변경 (배경색 변화)
- **아이콘**: PR(🔀), Issue(🔵), CI 성공(✅), CI 실패(❌)

---

## 3-2. Slack 알림

### 백엔드
- **엔드포인트**: `GET /sse/notification/slack`
- **전송 주기**: 2~8초 랜덤
- **전송 데이터** (JSON):
  ```json
  {
    "channel": "#general",
    "sender": "김개발",
    "message": "배포 완료했습니다 🚀",
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **시뮬레이션**: 채널 3개 (#general, #dev, #random), 사용자 5명, 미리 정의된 메시지 풀

### 프론트엔드
- **레이아웃**: Slack 스타일
  - 좌측: 채널 리스트 (읽지 않은 메시지 수 배지)
  - 우측: 선택된 채널의 메시지 목록
  - 새 메시지가 오면 해당 채널 배지 증가 + 토스트 알림

---

## 3-3. 쇼핑몰 주문 상태

### 백엔드
- **엔드포인트**: `GET /sse/notification/order`
- **REST 엔드포인트**: `POST /api/notification/order` (주문하기)
- **전송 주기**: 이벤트 기반 (상태 변경 시)
- **전송 데이터** (JSON):
  ```json
  {
    "orderId": "ORD-001",
    "productName": "맥북 프로 14인치",
    "status": "SHIPPING",
    "statusText": "배송 중",
    "updatedAt": "2026-03-23T14:30:00",
    "history": [
      {"status": "ORDERED", "text": "주문 접수", "time": "14:25:00"},
      {"status": "PREPARING", "text": "상품 준비 중", "time": "14:27:00"},
      {"status": "SHIPPING", "text": "배송 중", "time": "14:30:00"}
    ]
  }
  ```
- **상태 흐름**: ORDERED → PREPARING → SHIPPING → DELIVERED
- **시뮬레이션**: 주문 후 5초 간격으로 다음 상태로 자동 진행

### 프론트엔드
- **레이아웃**: 쿠팡/네이버 주문 상태 페이지 스타일
  - 상단: 주문하기 버튼 (클릭하면 랜덤 상품 주문)
  - 중단: 주문 상태 스텝바 (● 주문접수 → ● 준비중 → ● 배송중 → ● 배송완료)
  - 하단: 주문 목록 (여러 개 주문 가능)

---

## 3-4. SNS 알림

### 백엔드
- **엔드포인트**: `GET /sse/notification/sns`
- **전송 주기**: 1~5초 랜덤
- **전송 데이터** (JSON):
  ```json
  {
    "type": "LIKE",
    "actor": "친구A",
    "target": "제주도 여행 사진",
    "timestamp": "2026-03-23T14:30:00"
  }
  ```
- **알림 타입**: LIKE, COMMENT, FOLLOW, MENTION
- **시뮬레이션**: 랜덤 사용자가 랜덤 게시글에 반응

### 프론트엔드
- **레이아웃**: 인스타그램 알림탭 스타일
  - 알림 리스트 (프로필 아이콘 + "친구A님이 좋아요를 눌렀습니다" + 시간)
  - 새 알림은 상단에 추가 + 배경 하이라이트
  - 타입별 아이콘: ❤️ 좋아요, 💬 댓글, 👤 팔로우, @멘션

---

# 4. AI/LLM 스트리밍

## 4-1. ChatGPT식 스트리밍

### 백엔드
- **SSE 엔드포인트**: `GET /sse/ai/streaming?prompt={prompt}`
- **전송 주기**: 30~80ms 간격 (토큰 하나씩)
- **전송 데이터**:
  ```json
  { "token": "안", "done": false }
  { "token": "녕", "done": false }
  { "token": "하", "done": false }
  ...
  { "token": "", "done": true }
  ```
- **시뮬레이션**: 미리 준비된 응답 텍스트를 한 글자씩 전송. prompt 키워드에 따라 다른 응답 선택.
  - "자기소개" → 자기소개 텍스트
  - "코드" → 코드 블록 포함 텍스트
  - 기타 → 기본 인사 텍스트

### 프론트엔드
- **레이아웃**: ChatGPT 스타일
  - 채팅 영역: 사용자 메시지(우측) + AI 응답(좌측)
  - 하단: 입력창 + 전송 버튼
  - AI 응답이 글자 하나씩 나타남 (타이핑 효과)
  - 스트리밍 중이면 전송 버튼 비활성화
- **마크다운**: 코드 블록( ``` )은 배경색 구분 (간단한 파싱)

---

# 5. 진행 상황 표시

## 5-1. 파일 변환 진행률

### 백엔드
- **SSE 엔드포인트**: `GET /sse/progress/upload?fileName={name}`
- **전송 주기**: 0.5초
- **전송 데이터** (JSON):
  ```json
  {
    "fileName": "video.mp4",
    "stage": "CONVERTING",
    "stageText": "변환 중",
    "percent": 65,
    "speed": "12.5 MB/s",
    "estimatedSeconds": 14,
    "status": "IN_PROGRESS"
  }
  ```
- **단계**: UPLOADING → VALIDATING → CONVERTING → COMPLETE (또는 FAILED)
- **시뮬레이션**: 각 단계별 퍼센트가 0→100으로 증가 후 다음 단계로.

### 프론트엔드
- **레이아웃**:
  - 파일 선택 UI (실제 업로드 없이, 파일명만 입력)
  - 진행률 바 (퍼센트 + 단계명)
  - 전체 단계 표시 (현재 단계 하이라이트)
  - 속도/남은 시간 표시
- **완료 시**: 초록색 체크마크 + "변환 완료"

---

## 5-2. 배치 작업

### 백엔드
- **SSE 엔드포인트**: `GET /sse/progress/batch`
- **전송 주기**: 1초
- **전송 데이터** (JSON):
  ```json
  {
    "jobName": "회원 데이터 마이그레이션",
    "totalItems": 10000,
    "processedItems": 3456,
    "successCount": 3400,
    "failCount": 56,
    "percent": 34.6,
    "currentItem": "user_3456@example.com",
    "elapsedSeconds": 120,
    "estimatedTotalSeconds": 347,
    "status": "RUNNING"
  }
  ```
- **시뮬레이션**: 총 10,000건 처리. 초당 약 30건 처리. 랜덤으로 1~2% 실패.

### 프론트엔드
- **레이아웃**: Jenkins/Spring Batch Admin 스타일
  - 상단: 작업명 + 시작 버튼
  - 프로그레스 바 (처리건수/전체건수)
  - 통계: 성공/실패 건수, 처리 속도, 경과 시간, 예상 완료 시간
  - 실시간 로그: 현재 처리 중인 항목 표시
- **실패 항목**: 빨간색으로 표시

---

## 5-3. 배포 파이프라인

### 백엔드
- **SSE 엔드포인트**: `GET /sse/progress/deploy`
- **전송 주기**: 이벤트 기반 (단계 변경 시)
- **전송 데이터** (JSON):
  ```json
  {
    "pipelineId": "deploy-001",
    "stages": [
      {"name": "소스 체크아웃", "status": "COMPLETED", "duration": 3},
      {"name": "빌드", "status": "COMPLETED", "duration": 45},
      {"name": "단위 테스트", "status": "RUNNING", "duration": null, "log": "Running test 12/50..."},
      {"name": "Docker 이미지 빌드", "status": "PENDING", "duration": null},
      {"name": "배포", "status": "PENDING", "duration": null},
      {"name": "헬스체크", "status": "PENDING", "duration": null}
    ],
    "overallStatus": "RUNNING",
    "startedAt": "2026-03-23T14:25:00"
  }
  ```
- **단계별 상태**: PENDING → RUNNING → COMPLETED / FAILED
- **시뮬레이션**: 각 단계가 3~15초 걸림. 빌드/테스트는 오래 걸리고, 체크아웃은 빠름.

### 프론트엔드
- **레이아웃**: GitHub Actions / Jenkins 파이프라인 스타일
  - 배포 시작 버튼
  - 파이프라인 단계가 가로로 나열 (→ 화살표 연결)
  - 각 단계: ⏳ 대기(회색) → 🔄 진행중(파란색+회전) → ✅ 성공(초록색) / ❌ 실패(빨간색)
  - 현재 단계의 로그 메시지 표시
  - 전체 소요 시간 타이머

---

# 외부 라이브러리 (CDN)

| 라이브러리 | 용도 | 사용 예제 |
|-----------|------|----------|
| TradingView Lightweight Charts | 캔들스틱 차트 | 주식 시세 |
| Chart.js | 라인/바/도넛 차트 | 서버 대시보드, IoT |
| Leaflet.js + OpenStreetMap | 지도 | 배달 추적 |

나머지는 전부 순수 HTML + CSS + JS로 구현.
