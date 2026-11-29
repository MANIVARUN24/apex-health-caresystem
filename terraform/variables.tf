variable "aws_region" {
  description = "AWS region for provisioning microservices infrastructure"
  type        = string
  default     = "us-east-1"
}

variable "environment" {
  description = "Deployment environment name"
  type        = string
  default     = "production"
}

variable "vpc_cidr" {
  description = "CIDR block for the dedicated ApexCare VPC"
  type        = string
  default     = "10.0.0.0/16"
}

variable "public_subnet_cidrs" {
  description = "CIDR blocks for public subnets (ALB & Gateway)"
  type        = list(string)
  default     = ["10.0.1.0/24", "10.0.2.0/24"]
}

variable "private_subnet_cidrs" {
  description = "CIDR blocks for private subnets (Microservices & Databases)"
  type        = list(string)
  default     = ["10.0.10.0/24", "10.0.11.0/24"]
}

variable "db_username" {
  description = "Master username for PostgreSQL database instance"
  type        = string
  default     = "apexcare_admin"
}

variable "db_password" {
  description = "Master password for PostgreSQL database instance"
  type        = string
  sensitive   = true
  default     = "ApexCare2026SecurePass!"
}

variable "db_instance_class" {
  description = "RDS instance class"
  type        = string
  default     = "db.t4g.micro"
}

variable "jwt_secret" {
  description = "HMAC-SHA256 secret key for signing JWT tokens"
  type        = string
  sensitive   = true
  default     = "ApexCareDistributedHealthcareSystemSecretKey2026SecureProductionToken"
}

variable "gateway_container_port" {
  description = "Port exposed by the API Gateway container"
  type        = number
  default     = 8080
}
