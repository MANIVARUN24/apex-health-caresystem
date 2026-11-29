output "alb_dns_name" {
  description = "Public Application Load Balancer DNS endpoint"
  value       = aws_lb.apexcare_alb.dns_name
}

output "rds_endpoint" {
  description = "Private PostgreSQL database connection endpoint"
  value       = aws_db_instance.apexcare_postgres.endpoint
}

output "ecs_cluster_name" {
  description = "ECS Microservices cluster name"
  value       = aws_ecs_cluster.apexcare_cluster.name
}

output "live_render_deployment_url" {
  description = "Active live cloud deployment endpoint on Render"
  value       = "https://apex-health-caresystem.onrender.com"
}
