locals {
  scripts_prefix = "perf"

  scripts_container = {
    name       = "scripts"
    image      = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/amazon/aws-cli:${var.aws_cli_version}"
    essential  = false
    entryPoint = ["sh", "-c"]
    command    = ["aws s3 sync s3://${aws_s3_bucket.storage.bucket}/${local.scripts_prefix}/ /scripts/ && cp /etc/pki/tls/certs/ca-bundle.crt /scripts/ca.crt"]

    mountPoints = [{ sourceVolume = "scripts", containerPath = "/scripts" }]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.app.name
        awslogs-region        = var.region
        awslogs-stream-prefix = "scripts"
      }
    }
  }

  runner_mount = [{ sourceVolume = "scripts", containerPath = "/scripts", readOnly = true }]
}

resource "aws_iam_role" "runner" {
  name               = "${local.name}-runner"
  description        = "k6 and tool tasks for deepple-perf"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_trust.json
}

data "aws_iam_policy_document" "runner" {
  statement {
    sid       = "ListScripts"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.storage.arn]

    condition {
      test     = "StringLike"
      variable = "s3:prefix"
      values   = ["${local.scripts_prefix}/*"]
    }
  }

  statement {
    sid       = "ReadScripts"
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.storage.arn}/${local.scripts_prefix}/*"]
  }
}

resource "aws_iam_role_policy" "runner" {
  name   = "runner"
  role   = aws_iam_role.runner.id
  policy = data.aws_iam_policy_document.runner.json
}

resource "aws_ecs_task_definition" "k6" {
  family                   = "${local.name}-k6"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.k6.cpu
  memory                   = var.k6.memory
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.runner.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "ARM64"
  }

  volume {
    name = "scripts"
  }

  container_definitions = jsonencode([
    local.scripts_container,
    {
      name             = "k6"
      image            = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/grafana/k6:${var.k6.version}"
      essential        = true
      workingDirectory = "/scripts/k6"
      command          = ["run", "--out", "opentelemetry", "feed.js"]
      dependsOn        = [{ containerName = "scripts", condition = "SUCCESS" }]
      mountPoints      = local.runner_mount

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

resource "aws_ecs_task_definition" "mysql" {
  family                   = "${local.name}-mysql"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.runner.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "ARM64"
  }

  volume {
    name = "scripts"
  }

  container_definitions = jsonencode([
    local.scripts_container,
    {
      name        = "mysql"
      image       = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/library/mysql:${var.mysql_client_version}"
      essential   = true
      entryPoint  = ["sh", "-c"]
      command     = ["mysql --table -h \"$MYSQL_HOST\" -u \"$MYSQL_USER\" -p\"$MYSQL_PASSWORD\" \"$MYSQL_DATABASE\" < \"/scripts/sql/$SQL_FILE\""]
      dependsOn   = [{ containerName = "scripts", condition = "SUCCESS" }]
      mountPoints = local.runner_mount

      environment = [
        { name = "MYSQL_HOST", value = aws_db_instance.this.address },
        { name = "MYSQL_USER", value = aws_db_instance.this.username },
        { name = "MYSQL_DATABASE", value = aws_db_instance.this.db_name },
        { name = "SQL_FILE", value = "seed.sql" },
      ]
      secrets = [{ name = "MYSQL_PASSWORD", valueFrom = local.app_secrets.MYSQL_PASSWORD }]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.app.name
          awslogs-region        = var.region
          awslogs-stream-prefix = "mysql"
        }
      }
    },
  ])
}

resource "aws_ecs_task_definition" "redis" {
  family                   = "${local.name}-redis"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 256
  memory                   = 512
  execution_role_arn       = aws_iam_role.execution.arn
  task_role_arn            = aws_iam_role.runner.arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "ARM64"
  }

  volume {
    name = "scripts"
  }

  container_definitions = jsonencode([
    local.scripts_container,
    {
      name        = "redis"
      image       = "${var.account_id}.dkr.ecr.${var.region}.amazonaws.com/docker-hub/valkey/valkey:${var.valkey_client_version}"
      essential   = true
      entryPoint  = ["sh", "-c"]
      command     = ["sh \"/scripts/redis/$SCRIPT\""]
      dependsOn   = [{ containerName = "scripts", condition = "SUCCESS" }]
      mountPoints = local.runner_mount

      environment = [
        { name = "REDIS_HOST", value = aws_elasticache_serverless_cache.this.endpoint[0].address },
        { name = "SCRIPT", value = "bust-home.sh" },
      ]

      logConfiguration = {
        logDriver = "awslogs"
        options = {
          awslogs-group         = aws_cloudwatch_log_group.app.name
          awslogs-region        = var.region
          awslogs-stream-prefix = "redis"
        }
      }
    },
  ])
}
