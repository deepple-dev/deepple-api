resource "grafana_folder" "deepple" {
  title = "deepple"
}

locals {
  user_requests   = "deployment_environment_name=\"ENV\", uri!~\"/v3/api-docs.*|/swagger-ui.*\""
  requests        = "http_server_requests_milliseconds_count{${local.user_requests}}"
  enough_requests = "and on() sum(increase(${local.requests}[5m])) >= 10"
  sends           = "notification_sends_total{deployment_environment_name=\"ENV\"}"
  failed_sends    = "notification_sends_total{deployment_environment_name=\"ENV\", outcome=\"failure\"}"

  alert_rules = {
    high_error_rate = {
      title     = "High error rate"
      severity  = "critical"
      query     = "sum(rate(http_server_requests_milliseconds_count{${local.user_requests}, outcome=\"SERVER_ERROR\"}[5m])) / sum(rate(${local.requests}[5m])) ${local.enough_requests}"
      evaluator = { type = "gt", value = 0.05 }
      for       = "1m"
      no_data   = "OK"
      what      = "5xx 응답 비율 {{ humanizePercentage $values.A.Value }} (> 5%, 5분간, 요청 10건 이상일 때)"
      why       = "- 처리 못 한 예외\n- DB·Redis·외부 API 장애"
      how       = "- Sentry에서 같은 시각 이슈 확인\n- Grafana Explore에서 같은 시각 ERROR 로그·trace 확인"
    }
    high_latency = {
      title     = "High latency"
      severity  = "critical"
      query     = "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_milliseconds_bucket{${local.user_requests}}[5m]))) ${local.enough_requests}"
      evaluator = { type = "gt", value = 1000 }
      for       = "10m"
      no_data   = "OK"
      what      = "응답 시간 p95 {{ printf \"%.0f\" $values.A.Value }}ms (> 1000ms, 10분 지속, 요청 10건 이상일 때)"
      why       = "- DB slow query·커넥션 부족\n- 외부 API 지연 (Bizgo, Google, Apple)\n- GC 증가"
      how       = "- deepple-api 대시보드에서 엔드포인트별 p95와 DB 커넥션·GC 확인\n- Application Observability에서 느린 trace 확인"
    }
    metrics_missing = {
      title     = "Metrics missing"
      severity  = "critical"
      query     = "count(target_info{deployment_environment_name=\"ENV\", service_name=\"deepple-api\"})"
      evaluator = { type = "lt", value = 1 }
      for       = "5m"
      no_data   = "Alerting"
      what      = "앱 지표가 5분 넘게 들어오지 않음"
      why       = "- 앱 task 중지·재시작 반복\n- Alloy 중지\n- Alloy → Grafana Cloud 전송 실패 (토큰 만료 등)"
      how       = "- ECS에서 앱·Alloy 서비스 상태 확인\n- CloudWatch `/ecs/deepple-ENV`에서 앱·Alloy 로그 확인"
    }
    db_connection_pending = {
      title     = "DB connections pending"
      severity  = "warning"
      query     = "max(hikaricp_connections_pending{deployment_environment_name=\"ENV\"})"
      evaluator = { type = "gt", value = 0 }
      for       = "5m"
      no_data   = "OK"
      what      = "DB 커넥션을 기다리는 요청 {{ printf \"%.0f\" $values.A.Value }}개 (> 0, 5분 지속)"
      why       = "- slow query로 커넥션 반환 지연\n- 트래픽 대비 커넥션 풀 크기 부족"
      how       = "- deepple-api 대시보드에서 활성·대기 커넥션 확인\n- Application Observability에서 slow query trace 확인"
    }
    event_publication_stuck = {
      title     = "Event publications stuck"
      severity  = "warning"
      query     = "max(event_publication_incomplete_oldest_age_seconds{deployment_environment_name=\"ENV\"})"
      evaluator = { type = "gt", value = 1800 }
      for       = "5m"
      no_data   = "OK"
      what      = "가장 오래된 미완료 이벤트 발행 기록 {{ printf \"%.0f\" $values.A.Value }}초 (> 30분, 5분 지속)"
      why       = "- Kafka 브로커 중지로 외부화 실패\n- 핸들러 실패가 재제출 10번을 다 씀"
      how       = "- `event_publication`에서 완료되지 않은 기록의 `listener_id`·`event_type`·`completion_attempts` 확인\n- Sentry에서 같은 이벤트의 핸들러 오류 확인\n- 원인을 고친 뒤 `completion_attempts`를 0으로 되돌려 재제출\n- 다시 시도해도 성공할 수 없는 기록(리스너가 없어짐 등)은 삭제"
    }
    kafka_dead_letters = {
      title     = "Kafka messages dead-lettered"
      severity  = "warning"
      query     = "sum(increase(kafka_dlt_records_total{deployment_environment_name=\"ENV\"}[10m]))"
      evaluator = { type = "gt", value = 0 }
      for       = "0s"
      no_data   = "OK"
      what      = "최근 10분 동안 DLT로 간 Kafka 메시지 {{ printf \"%.0f\" $values.A.Value }}개"
      why       = "- 소비자 버그·데이터 문제로 바로 DLT로 가는 예외\n- DB·외부 장애가 재시도(약 16초)보다 길게 이어짐\n- 다른 토픽 이벤트가 아직 처리되지 않음(예: 하트 잔액 행이 없는 구매·미션 이벤트)"
      how       = "- Sentry·Grafana Explore에서 `Kafka 메시지를 DLT로 보냄` ERROR 로그의 `topic`·`consumerGroup`·예외 확인\n- 원인을 고친 뒤 `POST /admin/kafka/dead-letters/{topic}/replay`(SUPER_ADMIN)로 재처리"
    }
    notification_send_failures = {
      title     = "Notification sends failing"
      severity  = "warning"
      query     = "sum(increase(${local.failed_sends}[1h])) / sum(increase(${local.sends}[1h])) and on() sum(increase(${local.sends}[1h])) >= 3"
      evaluator = { type = "gt", value = 0.5 }
      for       = "5m"
      no_data   = "OK"
      what      = "알림 발송 실패 비율 {{ humanizePercentage $values.A.Value }} (> 50%, 1시간, 발송 3건 이상일 때)"
      why       = "- Firebase 초기화·인증 실패 (workload identity, 서비스 계정 권한)\n- FCM 장애\n- 만료된 기기 토큰 증가"
      how       = "- Grafana Explore·CloudWatch `/ecs/deepple-ENV`에서 `알림 전송 실패` WARN 로그의 `errorCode`·원인 예외 확인\n- `notifications`에서 `FAILED_EXCEPTION` 기록의 `type`·`receiver_id` 확인"
    }
    old_gen_usage = {
      title     = "High old gen usage after GC"
      severity  = "warning"
      query     = "max(jvm_gc_live_data_size_bytes{deployment_environment_name=\"ENV\"} / jvm_gc_max_data_size_bytes{deployment_environment_name=\"ENV\"})"
      evaluator = { type = "gt", value = 0.9 }
      for       = "15m"
      no_data   = "OK"
      what      = "GC 후 old gen 사용률 {{ humanizePercentage $values.A.Value }} (> 90%, 15분 지속)"
      why       = "- 메모리 누수\n- heap 크기 부족"
      how       = "- deepple-api 대시보드에서 old gen·heap 추이 확인\n- 최근 배포 확인"
    }
  }
}

resource "grafana_rule_group" "deepple_api" {
  for_each = var.environments

  name             = "deepple-api-${each.key}"
  folder_uid       = grafana_folder.deepple.uid
  interval_seconds = 60

  dynamic "rule" {
    for_each = local.alert_rules

    content {
      name           = rule.value.title
      condition      = "B"
      for            = rule.value.for
      no_data_state  = rule.value.no_data
      exec_err_state = "Error"
      is_paused      = each.value.paused

      labels = {
        env      = each.key
        service  = "deepple-${each.key}-api"
        severity = rule.value.severity
      }

      annotations = {
        title   = rule.value.title
        what    = replace(rule.value.what, "ENV", each.key)
        why     = rule.value.why
        how     = replace(rule.value.how, "ENV", each.key)
        mention = rule.value.severity == "critical" ? "<@&${each.value.mention_role_id}>" : ""
      }

      data {
        ref_id         = "A"
        datasource_uid = var.prometheus_datasource_uid

        relative_time_range {
          from = 600
          to   = 0
        }

        model = jsonencode({
          refId   = "A"
          expr    = replace(rule.value.query, "ENV", each.key)
          instant = true
        })
      }

      data {
        ref_id         = "B"
        datasource_uid = "__expr__"

        relative_time_range {
          from = 0
          to   = 0
        }

        model = jsonencode({
          refId      = "B"
          type       = "threshold"
          expression = "A"
          conditions = [{ evaluator = { type = rule.value.evaluator.type, params = [rule.value.evaluator.value] } }]
        })
      }
    }
  }
}
