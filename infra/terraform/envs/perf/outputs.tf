output "cluster" {
  value = aws_ecs_cluster.this.name
}

output "app_service" {
  value = aws_ecs_service.app.name
}

output "alb_url" {
  value = "http://${aws_lb.this.dns_name}"
}

output "k6_scripts_uri" {
  value = "s3://${aws_s3_bucket.storage.bucket}/${local.k6_scripts_prefix}/"
}

output "k6_network_configuration" {
  value = jsonencode({
    awsvpcConfiguration = {
      subnets        = module.vpc.private_subnets
      securityGroups = [aws_security_group.k6.id]
      assignPublicIp = "DISABLED"
    }
  })
}

output "k6_task_definition" {
  value = aws_ecs_task_definition.k6.family
}

output "kafka_instance_id" {
  value = aws_instance.kafka.id
}
