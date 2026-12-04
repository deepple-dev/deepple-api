# 피드 성능 테스트

perf 환경(`infra/terraform/envs/perf`)에서 피드를 측정한다. 환경을 띄우고 task를 실행하는 방법은 [Terraform README](../infra/terraform/README.md#perf)에 있다.

## 확인하는 것

1. 피드가 버티는 최대 처리량과 그때 병목
2. 캐시가 비는 순간의 동작 (홈 목록 전역 락, 피드 본문, 좋아요한 피드 목록)
3. 좋아요·댓글 수가 몰릴 때 Redis·DB 값이 맞는지

## 시드 데이터 (`sql/seed.sql`)

빈 DB에서만 실행된다. 로컬에서 63초, 행 약 300만 개다.

| 데이터 | 양 | 규칙 |
|---|---|---|
| 회원 | 5만 명 | id 1~50000, 전화번호 `0100` + id 7자리, 짝수 id는 여성, 등급은 `floor(id/2) % 10`이 0이면 다이아몬드, 1~3이면 골드, 나머지 실버 |
| 피드 | 10만 개 + 공식 20개 | 작성자 등급을 따른다. 7의 배수 id는 투표, 50의 배수는 신고로 숨김, 97의 배수는 삭제. 10개 중 1개는 사진, 나머지는 배경. 공식 피드는 사진 3장 |
| 좋아요 | 약 208만 | 피드당 0~40 |
| 댓글 | 약 60만 | 피드당 0~10, 최상위 댓글의 1/5에 답글 |
| 투표 | 약 14만 | 투표 피드당 10 |

엣지용 데이터:

| 대상 | id | 내용 |
|---|---|---|
| 인기 피드 | 피드 1·2·3 | 실버 회원 8의 글, 좋아요 1만·댓글 약 3,600(답글 포함) |
| 좋아요가 많은 회원 | 회원 1~10 | 피드 5천 개에 좋아요 |
| 차단이 많은 회원 | 회원 11~20 | 500명 차단 |

k6 일반 사용자는 회원 1002번부터 VU마다 한 명씩 쓴다. 로그인 요청은 `type:auth`, 피드 API는 `type:api` 태그가 붙고, threshold는 `type:api`만 본다.

## 시나리오

### 기본 부하 (`k6/feed.js`)

VU마다 회원 한 명으로 로그인해 아래 행동을 비중대로 반복한다. 처음 워밍업 구간(`warmup` scenario)은 threshold에서 뺀다.

| 행동 | 비중 |
|---|---|
| 홈 1~3페이지 스크롤 | 50% |
| 피드 상세 | 20% |
| 댓글 보기 (다음 페이지·답글 일부) | 15% |
| 좋아요·취소 | 10% |
| 댓글 쓰기 | 3% |
| 투표 | 1% |
| 글 쓰기 | 1% |

같은 시간 동안 `heavy` scenario가 좋아요·차단이 많은 회원으로 초당 2번 홈을 연다.

| 환경 변수 | 값 |
|---|---|
| `PROFILE` | `smoke`(워밍업 30초 + 1분), `load`(목표 유지 10분), `stress`(목표의 1→4배, 18분), `soak`(목표 유지 70분) |
| `TARGET` | 초당 반복 수. 기본 150 (요청은 반복당 1~3개) |
| `EXTRA` | `publish-burst`: 가운데 1/3 구간에 초당 `PUBLISH_RATE`(기본 20)개 글 쓰기를 더한다 |

### 인기 피드 (`k6/hot-feed.js`)

실버 회원들이 피드 1·2·3에 좋아요·취소(70%)와 댓글(30%)을 초당 `RATE`(기본 100)번, `DURATION`(기본 5m) 동안 보낸다. 끝나면 API로 본 좋아요·댓글 수를 로그에 남긴다.

## 캐시 지우기 (`redis/`)

부하를 주는 도중에 `deepple-perf-redis` task를 실행해 캐시가 비는 순간을 만든다. 실행 시각을 기록해 두고 Grafana에서 그 시각 전후를 비교한다.

| `SCRIPT` | 지우는 키 | 보는 것 |
|---|---|---|
| `bust-home.sh` | 홈 목록 6개 | 전역 락 대기(3초 넘으면 에러), 홈 응답 시간 |
| `bust-snapshots.sh` | 피드 95000~110000 본문, 작성자 전체 | 피드 조회 DB 부하 |
| `bust-liked.sh` | 회원 1~10의 좋아요한 피드 목록 | 5천 개 적재 시간, Redis 지연 |
| `bust-counts.sh` | 피드 1·2·3의 좋아요·댓글 수 | 쓰는 도중 캐시가 비었을 때 수가 틀어지는지 |

## 정합성 확인 (`sql/check-counts.sql`)

인기 피드 테스트가 끝나고 1분 넘게 기다린 뒤(수가 DB로 반영되는 주기) `SQL_FILE=check-counts.sql`로 실행한다. 피드 1·2·3의 저장된 수(`feed_counts`)와 실제 행 수(`feed_likes`, `feed_comments`)를 비교하고, k6 로그의 API 값과도 비교한다.

- 시드는 빈 DB에서만 들어간다. 다시 넣으려면 destroy 후 다시 apply한다. DB만 비우면 Redis에 남은 캐시(홈 목록, 본문, 좋아요 목록, 수)가 새 데이터와 어긋난다. 수는 Redis 값이 DB보다 우선이라, 다음 증감 때 예전 값이 `feed_counts`에 반영된다.

## 실행 예

k6 task의 기본 command는 `feed.js`(`PROFILE=smoke`)다. 다른 설정은 `--overrides`로 넘긴다.

```json
{"containerOverrides":[{"name":"k6","environment":[{"name":"PROFILE","value":"load"},{"name":"TARGET","value":"150"}]}]}
```

```json
{"containerOverrides":[{"name":"k6","command":["run","--out","opentelemetry","hot-feed.js"],"environment":[{"name":"RATE","value":"100"}]}]}
```

```json
{"containerOverrides":[{"name":"redis","environment":[{"name":"SCRIPT","value":"bust-home.sh"}]}]}
```

- 캐시 지우기 로그에는 시작·끝 시각이 남는다. `bust-snapshots.sh`는 키 약 6.5만 개를 지워 수십 초 걸릴 수 있다.

## 측정 순서

1. apply → 앱 healthy 확인 → 스크립트 올리기 → 시드(`deepple-perf-mysql`)
2. `PROFILE=smoke`로 설정 확인
3. `PROFILE=stress`로 한계 찾기 → 한계의 절반쯤을 `TARGET`으로 정한다
4. `PROFILE=load`로 기준 측정, 도중에 `bust-home.sh`·`bust-snapshots.sh`·`bust-liked.sh`를 5분 간격으로 실행
5. `EXTRA=publish-burst`로 글 쓰기가 몰릴 때 홈 응답 확인
6. 인기 피드 테스트, 도중에 `bust-counts.sh` 실행 → 정합성 확인
7. `PROFILE=soak`로 1시간 캐시 만료를 넘겨 본다
8. 결과 기록 후 destroy
