# deepple-api

데이팅 앱 딥플의 백엔드 API 서버예요.

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 언어·프레임워크 | Java 21, Spring Boot 4.1, Spring Modulith 2.1 |
| DB·캐시 | MySQL 8.4, Valkey 8 |
| 메시징 | Kafka 4.2 |
| 관측 | OpenTelemetry, Grafana Cloud, Sentry |
| 인프라 | AWS ECS Fargate, Terraform |

## 아키텍처

![아키텍처](docs/architecture.svg)

## 로컬 실행

- 요구 사항: JDK 21, Docker

### 로그인

| 대상 | 방법 |
|---|---|
| 회원 | 아무 번호 + 인증번호 `008008` |
| 관리자 | 가입 후 별도 승인 |
