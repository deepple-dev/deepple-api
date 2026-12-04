ephemeral "tls_private_key" "jwt" {
  algorithm = "RSA"
  rsa_bits  = 2048
}

ephemeral "random_password" "db" {
  length           = 32
  override_special = "!#%^*-_=+"
}

resource "aws_secretsmanager_secret" "app" {
  name                    = "${local.name}/app"
  description             = "perf 앱 secret (DB 비밀번호)"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "app" {
  secret_id = aws_secretsmanager_secret.app.id
  secret_string_wo = jsonencode({
    MYSQL_PASSWORD = ephemeral.random_password.db.result
  })
  secret_string_wo_version = 1
}

resource "aws_secretsmanager_secret" "jwt" {
  name                    = "${local.name}/jwt"
  description             = "perf JWT 서명 키 (RSA 개인 키)"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "jwt" {
  secret_id = aws_secretsmanager_secret.jwt.id
  secret_string_wo = jsonencode({
    JWT_PRIVATE_KEY = ephemeral.tls_private_key.jwt.private_key_pem_pkcs8
  })
  secret_string_wo_version = 1
}

data "aws_secretsmanager_secret" "grafana_cloud" {
  name = var.grafana_cloud_secret_name
}
