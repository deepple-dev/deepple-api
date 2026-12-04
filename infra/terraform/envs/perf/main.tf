locals {
  name = "deepple-perf"
}

resource "aws_service_discovery_private_dns_namespace" "this" {
  name = "${local.name}.local"
  vpc  = module.vpc.vpc_id
}
