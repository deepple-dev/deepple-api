locals {
  k6_scripts_prefix = "k6"
}

resource "aws_iam_role" "k6" {
  name               = "${local.name}-k6"
  description        = "k6 load generator role for deepple-perf"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_trust.json
}

data "aws_iam_policy_document" "k6" {
  statement {
    sid       = "ListScripts"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.storage.arn]

    condition {
      test     = "StringLike"
      variable = "s3:prefix"
      values   = ["${local.k6_scripts_prefix}/*"]
    }
  }

  statement {
    sid       = "ReadScripts"
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.storage.arn}/${local.k6_scripts_prefix}/*"]
  }
}

resource "aws_iam_role_policy" "k6" {
  name   = "k6"
  role   = aws_iam_role.k6.id
  policy = data.aws_iam_policy_document.k6.json
}

resource "aws_ecs_task_definition" "k6" {
  family                   = "${local.name}-k6"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.k6.cpu
  memory                   = var.k6.memory
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.k6.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "ARM64"
  }

  volume {
    name = "scripts"
  }

  container_definitions = jsonencode([
    {
      name      = "scripts"
      image     = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/amazon/aws-cli:${var.aws_cli_version}"
      essential = false
      command   = ["s3", "sync", "s3://${aws_s3_bucket.storage.bucket}/${local.k6_scripts_prefix}/", "/scripts/"]

      mountPoints = [{ sourceVolume = "scripts", containerPath = "/scripts" }]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.app.name
          awslogs-region        = var.region
          awslogs-stream-prefix = "k6-scripts"
        }
      }
    },
    {
      name             = "k6"
      image            = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/grafana/k6:${var.k6.version}"
      essential        = true
      workingDirectory = "/scripts"
      command          = ["run", "--out", "opentelemetry", "smoke.js"]
      dependsOn        = [{ containerName = "scripts", condition = "SUCCESS" }]

      mountPoints = [{ sourceVolume = "scripts", containerPath = "/scripts", readOnly = true }]

      environment = [
        { name = "BASE_URL", value = "http://${aws_lb.this.dns_name}" },
        { name = "VERIFICATION_CODE", value = local.test_verification_code },
        { name = "K6_OTEL_EXPORTER_PROTOCOL", value = "http/protobuf" },
        { name = "K6_OTEL_HTTP_EXPORTER_ENDPOINT", value = "${local.alloy_host}:4318" },
        { name = "K6_OTEL_HTTP_EXPORTER_INSECURE", value = "true" },
        { name = "K6_OTEL_METRIC_PREFIX", value = "k6_" },
        { name = "OTEL_RESOURCE_ATTRIBUTES", value = "deployment.environment.name=perf" },
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.app.name
          awslogs-region        = var.region
          awslogs-stream-prefix = "k6"
        }
      }
    },
  ])
}
