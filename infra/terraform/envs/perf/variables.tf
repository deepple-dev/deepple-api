variable "region" {
  description = "AWS 리전"
  type        = string
  default     = "ap-northeast-2"
}

variable "account_id" {
  description = "AWS 계정 ID"
  type        = string
  default     = "339713092351"
}

variable "image_tag" {
  description = "측정할 앱 이미지 태그(커밋 SHA). ECR deepple-api 저장소에 있어야 한다"
  type        = string
  default     = "74bfc3ab192518893e9d1e8e60691b3f5a369f5e"
}

variable "app" {
  description = "앱 task 크기와 개수. prod와 같은 크기로 두고, 측정 결과가 흔들리지 않게 Spot 없이 일반 Fargate로만 띄운다"
  type = object({
    cpu        = number
    memory     = number
    min_count  = number
    max_count  = number
    cpu_target = number
  })
  default = {
    cpu        = 1024
    memory     = 2048
    min_count  = 1
    max_count  = 1
    cpu_target = 50
  }
}

variable "db" {
  description = "RDS 설정. instance_class는 prod와 같게 둔다"
  type = object({
    instance_class    = string
    allocated_storage = number
  })
  default = {
    instance_class    = "db.t4g.small"
    allocated_storage = 20
  }
}

variable "kafka" {
  description = "Kafka EC2 설정. prod와 같게 둔다"
  type = object({
    version       = string
    instance_type = string
    volume_size   = number
  })
  default = {
    version       = "4.2.2"
    instance_type = "t4g.small"
    volume_size   = 20
  }
}

variable "k6" {
  description = "k6 부하 생성기 task 크기와 이미지 버전"
  type = object({
    version = string
    cpu     = number
    memory  = number
  })
  default = {
    version = "2.4.0"
    cpu     = 2048
    memory  = 4096
  }
}

variable "aws_cli_version" {
  description = "perf 스크립트를 S3에서 받는 aws-cli 이미지 버전"
  type        = string
  default     = "2.43.2"
}

variable "mysql_client_version" {
  description = "시드·정합성 확인 SQL을 실행하는 mysql 이미지 버전"
  type        = string
  default     = "8.4.13"
}

variable "valkey_client_version" {
  description = "캐시 키를 지우는 valkey 이미지 버전"
  type        = string
  default     = "8.1.11"
}

variable "alloy_version" {
  description = "Grafana Alloy 이미지 버전"
  type        = string
  default     = "v1.21.3"
}

variable "grafana_cloud_otlp_endpoint" {
  description = "Grafana Cloud OTLP 엔드포인트"
  type        = string
  default     = "https://otlp-gateway-prod-ap-northeast-0.grafana.net/otlp"
}

variable "grafana_cloud_instance_id" {
  description = "Grafana Cloud 스택 인스턴스 ID"
  type        = string
  default     = "1902666"
}

variable "grafana_cloud_secret_name" {
  description = "Alloy가 Grafana Cloud로 보낼 때 쓰는 토큰 secret. dev와 같은 스택이라 dev secret을 같이 쓴다"
  type        = string
  default     = "deepple-dev/grafana-cloud"
}
