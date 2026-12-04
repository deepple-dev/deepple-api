# Terraform

딥플의 AWS 인프라 코드이다. 계정 하나(`339713092351`), 리전 `ap-northeast-2`에서 환경(dev, prod)을 나눠 관리한다.

## 구조

```
infra/terraform/
├── bootstrap/   # state 저장용 S3 버킷
├── modules/     # 직접 작성한 재사용 모듈 (alerts)
└── envs/
    ├── shared/  # 계정 공통 (ECR, GitHub OIDC, Route 53, 알림, CloudTrail)
    ├── dev/     # 개발 서버 (dev-api.deepple.co.kr)
    ├── grafana/ # Grafana Cloud 알람·대시보드 (dev·prod 공용 스택 deepple)
    ├── prod/    # 운영 서버 (api.deepple.co.kr, 아직 apply 안 함)
    └── perf/    # 성능 테스트 서버 (prod와 같은 구성, 측정할 때만 띄움)
```

## 시작하기

1. Terraform 1.11 이상을 설치한다.
2. AWS 자격 증명을 설정하고 계정을 확인한다.
   ```bash
   aws sts get-caller-identity   # Account가 339713092351인지 확인
   ```
3. 작업할 환경 디렉터리에서 초기화한다. state는 S3에서 자동으로 가져온다.
   ```bash
   cd infra/terraform/envs/dev
   terraform init
   ```

`bootstrap/`은 실행하지 않는다. state 버킷은 이미 만들어져 있고, 다시 실행하면 같은 버킷을 새로 만들려다 실패한다.

## 작업 흐름

```bash
terraform fmt -recursive   # 포맷
terraform validate         # 문법 검사
terraform plan             # 변경 미리보기 (AWS는 바뀌지 않음)
terraform apply            # 실제 적용
```

- 코드 변경은 다른 코드와 같이 이슈 → 브랜치 → PR로 올린다.
- `apply` 전에 plan 결과의 생성·변경·삭제 수를 반드시 확인한다. 특히 삭제(`destroy`)와 교체(`replace`)가 있으면 이유를 확인한다.
- 환경은 `shared` → `dev` → `prod` 순서로 적용한다. dev에서 먼저 확인하고 prod에 적용한다.

## 환경

### dev

구성은 API Gateway HTTP API(`dev-api.deepple.co.kr`) → VPC Link → Cloud Map → ECS Fargate Spot 앱 task 1개(ARM) → RDS MySQL이다. Valkey는 별도 ECS service(`valkey.deepple-dev.local`)로 띄운다. Kafka도 별도 ECS service(`kafka.deepple-dev.local:9092`)로 띄운다(브로커 1대, KRaft combined mode). 앱의 지표·trace·로그는 Alloy ECS service(`alloy.deepple-dev.local`)를 거쳐 Grafana Cloud로 보낸다. 콘솔 로그는 CloudWatch(`/ecs/deepple-dev`)에 14일 보관한다. NAT 없이 퍼블릭 서브넷에서 실행하고 RDS는 비공개 서브넷에 둔다.

- 매일 02~08시(KST)에 앱·Alloy·Kafka와 RDS를 끈다. RDS·Alloy·Kafka는 08:00, 앱은 08:15에 켜진다. Valkey는 끄지 않는다.
  - 시각과 사용 여부는 `variables.tf`의 `nightly_shutdown` 기본값을 바꿔 apply한다.
  - 시각이나 사용 여부를 바꾸면 `envs/grafana`의 `environments.dev.quiet_hours`도 같이 바꾼다. 앱이 꺼져 있는 동안 Grafana 알림을 보내지 않는 시간대다.
  - 한 번만 바꿀 때는 `terraform apply -var 'nightly_shutdown={enabled=false,stop_hour=2,start_hour=8}'`처럼 넘긴다. 다음 apply 때 기본값으로 돌아간다.
  - 꺼져 있는 시간에 사용을 끄면 앱·Alloy·Kafka와 RDS는 꺼진 채로 남는다. 직접 켜야 한다.
- 이미지 버킷 `deepple-dev-storage`는 읽기 공개다.
- Valkey task가 바뀌면(Spot 회수, 장애) 데이터(인증번호, refresh token)가 사라진다.
- Kafka task가 바뀌면(야간 중지, Spot 회수, 배포) 토픽·메시지·오프셋이 사라진다. 앱이 시작할 때 토픽을 다시 만들고, 앱이 떠 있는 동안 브로커만 바뀌면 브로커가 파티션 6개로 자동 생성한다.
- DB·캐시 접속: RDS와 Valkey는 비공개라 앱 task를 거쳐 SSM 포트 포워딩으로 붙는다. 절차는 `/dev-connect` 스킬(`.claude/skills/dev-connect/SKILL.md`)에 있다.

### prod

코드만 있고 아직 apply하지 않았다. 출시 준비 때 띄운다.

- Kafka: 비공개 서브넷 첫 번째 AZ의 EC2 `t4g.small` 1대에서 `apache/kafka` 컨테이너를 user data로 띄운다(`kafka.deepple-prod.local:9092`, 토픽 자동 생성 끔). 데이터는 같은 AZ의 별도 EBS(gp3 20GB, `/var/lib/kafka/data`)에 두고 DLM이 매일 03:00(KST)에 스냅샷을 찍어 7개를 보관한다. 로그는 CloudWatch `/ec2/deepple-prod-kafka`에 남는다.
  - 지표: user data가 CloudWatch agent를 설치해 데이터 디스크·루트 디스크·메모리 사용률을 `CWAgent` namespace로 보낸다. 디스크 80%, 메모리 90%(10분 평균)를 넘으면 알린다. 데이터 디스크 알람은 15분간 값이 안 와도(agent 멈춤) 울린다. agent 설정(`kafka.tf`의 `kafka_agent_config`)을 바꾸면 user data가 바뀌어 인스턴스가 교체된다. 첫 apply 뒤 CloudWatch `CWAgent`에 지표 3개가 오는지, 평소 메모리 사용률이 90%보다 충분히 낮은지 확인한다.
  - 첫 apply: 앱이 Kafka보다 먼저 뜨면 토픽을 만들지 못하고 그대로 뜬다(자동 생성이 꺼져 있다). apply 뒤 Session Manager로 인스턴스에 붙어 `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list`로 토픽을 확인하고, 없으면 앱 service를 다시 배포한다(`aws ecs update-service --cluster deepple-prod --service deepple-prod-api --force-new-deployment`).
  - 접속: SSH 없이 Session Manager로 붙는다(`aws ssm start-session --target <인스턴스 ID>`).
  - OS 패치·Kafka 업그레이드: 평소 apply는 새 AMI를 무시한다. 패치할 때 `terraform apply -replace=aws_instance.kafka`로 최신 AMI 인스턴스로 바꾼다. Kafka 버전은 `variables.tf`의 `kafka.version`을 바꿔 apply하면 인스턴스가 교체된다. 교체되는 몇 분 동안 Kafka가 멈추고, 그동안 발행은 `event_publication`에 남았다가 재제출된다.
  - 복구: 볼륨이 손상되면 DLM 스냅샷으로 볼륨을 만들어 교체한다. 마지막 스냅샷 이후의 메시지·오프셋은 사라진다.

- 배포: `v1.2.3` 같은 태그를 push하면 `Deploy prod` 워크플로가 GitHub `prod` 환경 승인을 기다린다. 승인하면 dev에서 빌드한 그 커밋의 이미지를 확인(provenance)하고 버전 태그를 붙여 배포한다. 다시 빌드하지 않는다.
- 이미지가 없다고 실패하면: 앱 코드가 바뀌지 않은 커밋이라 dev 빌드가 돌지 않은 것이다. `Deploy` 워크플로를 그 커밋에서 수동 실행한 뒤 다시 실행한다.
- 되돌리기: Actions → `Deploy prod` → Run workflow에서 "Use workflow from"을 이전 버전 태그로 골라 실행한다. main에서 실행하면 아무것도 하지 않는다.
- ECR은 `v` 태그 이미지를 최근 20개까지 따로 보관한다.

### perf

성능 테스트 전용 환경이다. prod와 같은 크기(앱 1 vCPU·2GB, `db.t4g.small`, ElastiCache Serverless Valkey, Kafka EC2 `t4g.small`)로 띄우고, 같은 VPC 안의 k6 task가 내부 ALB로 부하를 준다. 측정할 때만 apply하고 끝나면 destroy한다. 켜 두면 시간당 약 $0.3가 든다.

- prod와 다른 점
  - 도메인·HTTPS 없이 내부 ALB(HTTP)만 둔다. 인터넷에서 접근할 수 없다.
  - 앱 task는 Spot 없이 일반 Fargate로 `app.min_count`~`app.max_count`개(기본 1개 고정)를 띄운다.
  - 알림, 배포 파이프라인, 이미지 처리 Lambda, CloudFront, 백업·스냅샷을 만들지 않는다. 이미지 결과 SQS queue는 앱이 시작하려면 있어야 해서 빈 queue만 둔다.
  - 앱은 prod 프로필로 띄우되 문자·푸시·Google Play 연동을 끄고, 모든 번호가 `008008`로 로그인되게 한다.
  - 지표·trace·로그의 환경 이름은 `perf`다. Grafana 대시보드에서 `env=perf`로 보고, dev·prod 알림 규칙에는 걸리지 않는다.
  - Grafana Cloud 토큰은 같은 스택을 쓰는 `deepple-dev/grafana-cloud`를 같이 쓴다.
- prod 구성이 바뀌면(task 크기, DB 등급, 앱 설정 등) perf도 같이 바꾼다. 측정 전에 `diff -r envs/prod envs/perf`로 차이를 확인한다.
- 앱 이미지는 `variables.tf`의 `image_tag`다. 측정할 커밋의 SHA로 바꿔 apply하거나 `-var image_tag=<SHA>`로 넘긴다.

띄우기와 지우기:

```bash
cd infra/terraform/envs/perf
terraform apply          # 15분쯤 걸린다 (RDS·ElastiCache 생성)
terraform destroy        # 끝나면 반드시 지운다
```

- destroy 전에 실행 중인 task(k6·mysql·redis)가 없는지 확인한다. Terraform이 관리하지 않는 task가 남아 있으면 cluster·subnet 삭제가 실패한다.
  ```bash
  aws ecs list-tasks --cluster deepple-perf   # 앱·Alloy 외에 있으면 aws ecs stop-task로 멈춘다
  ```

- 첫 apply에서 앱이 Kafka보다 먼저 뜨면 토픽을 만들지 못한다. 앱 로그에 Kafka 오류가 있으면 `aws ecs update-service --cluster deepple-perf --service deepple-perf-api --force-new-deployment`로 다시 띄운다.

perf 안에서 실행하는 task는 세 가지다. 모두 S3 `scripts_uri`의 `perf/` 디렉터리를 받아 실행하므로, 스크립트를 바꾸면 먼저 올린다(리포 루트에서 실행).

```bash
aws s3 sync perf "$(terraform -chdir=infra/terraform/envs/perf output -raw scripts_uri)" --delete
```

| task | 하는 일 | 바꾸는 값 |
|---|---|---|
| `deepple-perf-k6` | 부하 주기 (`perf/k6`, 기본 `feed.js`) | k6 `command`, 환경 변수 `PROFILE`·`TARGET` 등 |
| `deepple-perf-mysql` | SQL 실행 (`perf/sql`) | 환경 변수 `SQL_FILE` (기본 `seed.sql`) |
| `deepple-perf-redis` | 캐시 키 지우기 (`perf/redis`) | 환경 변수 `SCRIPT` (기본 `bust-home.sh`) |

```bash
aws ecs run-task --cluster deepple-perf --task-definition deepple-perf-k6 --launch-type FARGATE \
  --network-configuration "$(terraform -chdir=infra/terraform/envs/perf output -raw runner_network_configuration)"
```

- 다른 동작은 `--overrides`로 바꾼다. 예: `'{"containerOverrides":[{"name":"mysql","environment":[{"name":"SQL_FILE","value":"check-counts.sql"}]}]}'`
- 결과는 CloudWatch `/ecs/deepple-perf`의 `k6/`·`mysql/`·`redis/` 로그 스트림에 남는다. k6 지표는 `k6_` 접두어로 Grafana Cloud에 들어간다.
- k6 task(2 vCPU·4GB)의 CPU가 80%, 메모리가 90%를 넘으면 부하 생성기가 병목이므로 `k6` 변수로 키운다.
- 시나리오와 측정 순서는 [`perf/README.md`](../../perf/README.md)에 있다.

## Secret

Terraform은 secret을 만들기만 하고, 직접 넣는 값은 `aws secretsmanager put-secret-value`로 넣는다. 값이 코드와 state에 남지 않게 하려는 것이다.

| Secret | 내용 | 관리 |
|---|---|---|
| `deepple-dev/app` | `MYSQL_PASSWORD` | Terraform이 랜덤 생성 (state에 남지 않음) |
| `deepple-dev/jwt` | `JWT_PRIVATE_KEY` (RSA 2048 PKCS#8 PEM, 토큰 서명용) | Terraform이 랜덤 생성 (state에 남지 않음). 교체는 `secret_string_wo_version`을 올린다 |
| `deepple-dev/external` | App Store 앱 ID, Bizgo 키, Sentry DSN (키 이름은 `secrets.tf`의 `external_secret_keys`) | 직접 넣는다 |
| `deepple-prod/external` | dev와 같은 키 + `DEMO_ACCOUNT_PHONE_NUMBER`·`DEMO_ACCOUNT_CODE` | 직접 넣는다 |
| `deepple-dev/grafana-cloud` | Alloy가 Grafana Cloud로 보낼 때 쓰는 Access Policy 토큰 | 직접 넣는다 |
| `deepple-dev/alerts/discord-webhook` | `#alerts-dev` 웹훅 URL | 직접 넣는다 |
| `deepple/alerts/discord-webhook` (shared) | `#alerts-account` 웹훅 URL | 직접 넣는다 |
| `ecr-pullthroughcache/docker-hub` (shared) | ECR pull through cache용 Docker Hub access token | 직접 넣는다 |
| `deepple/grafana-terraform` (shared) | `envs/grafana`가 쓰는 Grafana 스택 서비스 계정 토큰 | 직접 넣는다 |

## Google (Firebase, Google Play)

키 파일 없이 Workload Identity Federation으로 앱 역할이 서비스 계정을 impersonate한다. 환경마다 Google Cloud 프로젝트를 나눈다.

| 환경 | 프로젝트 | 풀·공급자 | Firebase | Google Play |
|---|---|---|---|---|
| dev | `atwoz-d63ef` | `aws-deepple` / `deepple-dev` | `firebase-adminsdk-ox847` | `deepple-dev-play-verifier` |
| prod | `deepple-c5416` | | `firebase-adminsdk-fbsvc` | `deepple-play-verifier` |

## 알림

AWS 자원 알림은 `modules/alerts`(SNS 토픽 → Lambda → Discord 웹훅)로, 앱 지표 알림은 Grafana(`envs/grafana`)에서 같은 채널로 보낸다.

| 환경 | 채널 |
|---|---|
| shared | `#alerts-account` |
| dev | `#alerts-dev` |
| prod | `#alerts-prod` |

- 멘션 역할은 각 환경 `variables.tf`의 `discord_mention_role_id`로 정한다.
- prod Grafana 알림 규칙은 prod를 띄우기 전까지 멈춰 둔다(`envs/grafana`의 `environments.prod.paused`). 띄운 뒤 false로 바꿔 apply한다.
- `envs/grafana`는 실행 전에 Grafana 토큰을 환경 변수로 넘긴다.
  ```bash
  export GRAFANA_AUTH=$(aws secretsmanager get-secret-value --secret-id deepple/grafana-terraform --query SecretString --output text)
  ```

## state

- 저장 위치: S3 버킷 `deepple-terraform-state-339713092351`
- 환경마다 key를 나눈다(예: `envs/dev/terraform.tfstate`).
- S3 자체 잠금(`use_lockfile = true`)을 써서 같은 환경에 동시에 apply할 수 없다.
- 버전 관리가 켜져 있어 state가 깨지면 S3 콘솔에서 이전 버전으로 되돌릴 수 있다. 이전 버전은 90일 뒤 삭제되고, 최근 10개는 기간과 관계없이 남는다.

## 규칙

- `.terraform.lock.hcl`은 커밋한다. provider를 추가·업그레이드하면 CI(Linux)용 해시도 함께 기록한다.
  ```bash
  terraform providers lock -platform=darwin_arm64 -platform=linux_amd64
  ```
- Secret 값은 코드나 tfvars에 넣지 않는다. Secrets Manager를 쓴다.
- IAM 역할·정책의 `description`은 영문으로 쓴다. 한글은 apply 때 AWS가 거부한다.
- 커뮤니티 모듈은 버전을 고정한다(VPC는 `terraform-aws-modules/vpc/aws`).
- AWS 콘솔에서 Terraform이 관리하는 리소스를 직접 수정하지 않는다. 다음 apply 때 코드 상태로 되돌아간다.
- 모든 리소스에는 provider의 `default_tags`로 `Project`, `Stack`, `ManagedBy` 태그가 붙는다.
