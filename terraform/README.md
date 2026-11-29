# ApexCare Health Systems - Cloud Infrastructure as Code (Terraform)

This directory contains production-grade Terraform configurations for provisioning the cloud infrastructure supporting ApexCare's distributed microservices architecture.

## Provisioned Infrastructure Architecture

- **VPC & Networking**: Isolated Virtual Private Cloud (`10.0.0.0/16`) across multiple Availability Zones with public subnets (for ALB / Gateway) and private subnets (for microservices & databases).
- **Security Groups (Defense-in-Depth)**:
  - `alb_sg`: Public HTTP/HTTPS (Port 80/443).
  - `ecs_tasks_sg`: Ingress restricted exclusively to the Application Load Balancer.
  - `rds_sg`: Ingress restricted exclusively to microservice container tasks.
- **Relational Database Service (RDS)**: Multi-AZ PostgreSQL instance for Database-per-Service schemas (`auth_db`, `patient_db`, `appointment_db`, `billing_db`).
- **Elastic Container Service (ECS Fargate)**: Serverless container execution for stateless microservices.
- **Application Load Balancer (ALB)**: Public ingress load balancer performing health checks against `/actuator/health`.

## Usage Instructions

```bash
# Initialize Terraform and download AWS provider plugins
terraform init

# Validate configuration syntax
terraform validate

# Review execution plan
terraform plan

# Apply infrastructure changes
terraform apply
```
