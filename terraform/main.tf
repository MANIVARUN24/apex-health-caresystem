# ==============================================================================
# ApexCare Health Systems - Cloud Infrastructure as Code (Terraform)
# Provisions: VPC, Subnets, Internet Gateway, Security Groups, RDS PostgreSQL,
#             ECS Fargate Cluster & Application Load Balancer (ALB)
# ==============================================================================

data "aws_availability_zones" "available" {
  state = "available"
}

# ------------------------------------------------------------------------------
# 1. Virtual Private Cloud (VPC) & Networking
# ------------------------------------------------------------------------------
resource "aws_vpc" "apexcare_vpc" {
  cidr_block           = var.vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true

  tags = {
    Name = "apexcare-vpc-${var.environment}"
  }
}

resource "aws_internet_gateway" "apexcare_igw" {
  vpc_id = aws_vpc.apexcare_vpc.id

  tags = {
    Name = "apexcare-igw-${var.environment}"
  }
}

resource "aws_subnet" "public" {
  count                   = length(var.public_subnet_cidrs)
  vpc_id                  = aws_vpc.apexcare_vpc.id
  cidr_block              = var.public_subnet_cidrs[count.index]
  availability_zone       = data.aws_availability_zones.available.names[count.index]
  map_public_ip_on_launch = true

  tags = {
    Name = "apexcare-public-subnet-${count.index + 1}"
    Type = "Public"
  }
}

resource "aws_subnet" "private" {
  count             = length(var.private_subnet_cidrs)
  vpc_id            = aws_vpc.apexcare_vpc.id
  cidr_block        = var.private_subnet_cidrs[count.index]
  availability_zone = data.aws_availability_zones.available.names[count.index]

  tags = {
    Name = "apexcare-private-subnet-${count.index + 1}"
    Type = "Private"
  }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.apexcare_vpc.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.apexcare_igw.id
  }

  tags = {
    Name = "apexcare-public-rt"
  }
}

resource "aws_route_table_association" "public" {
  count          = length(aws_subnet.public)
  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

# ------------------------------------------------------------------------------
# 2. Security Groups (Defense in Depth)
# ------------------------------------------------------------------------------
# ALB Security Group: Inbound HTTP/HTTPS from Internet
resource "aws_security_group" "alb_sg" {
  name        = "apexcare-alb-sg-${var.environment}"
  description = "Controls public inbound traffic to Application Load Balancer"
  vpc_id      = aws_vpc.apexcare_vpc.id

  ingress {
    description = "Public HTTP"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Public HTTPS"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "apexcare-alb-sg"
  }
}

# ECS Tasks Security Group: Only accepts ingress from ALB
resource "aws_security_group" "ecs_tasks_sg" {
  name        = "apexcare-ecs-tasks-sg-${var.environment}"
  description = "Allows traffic only from ALB to microservice containers"
  vpc_id      = aws_vpc.apexcare_vpc.id

  ingress {
    description     = "Allow ALB to Gateway port"
    from_port       = var.gateway_container_port
    to_port         = var.gateway_container_port
    protocol        = "tcp"
    security_groups = [aws_security_group.alb_sg.id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "apexcare-ecs-tasks-sg"
  }
}

# Database Security Group: Only accepts ingress from ECS microservices
resource "aws_security_group" "rds_sg" {
  name        = "apexcare-rds-sg-${var.environment}"
  description = "Controls access to PostgreSQL databases from ECS microservices only"
  vpc_id      = aws_vpc.apexcare_vpc.id

  ingress {
    description     = "PostgreSQL from ECS microservices"
    from_port       = 5432
    to_port         = 5432
    protocol        = "tcp"
    security_groups = [aws_security_group.ecs_tasks_sg.id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Name = "apexcare-rds-sg"
  }
}

# ------------------------------------------------------------------------------
# 3. Managed Relational Database Service (RDS PostgreSQL)
# ------------------------------------------------------------------------------
resource "aws_db_subnet_group" "apexcare_db_subnet_group" {
  name        = "apexcare-db-subnet-group-${var.environment}"
  subnet_ids  = aws_subnet.private[*].id
  description = "Private database subnets for PostgreSQL"

  tags = {
    Name = "apexcare-db-subnets"
  }
}

resource "aws_db_instance" "apexcare_postgres" {
  identifier             = "apexcare-postgres-${var.environment}"
  allocated_storage      = 20
  max_allocated_storage  = 100
  engine                 = "postgres"
  engine_version         = "16"
  instance_class         = var.db_instance_class
  db_name                = "apexcare_db"
  username               = var.db_username
  password               = var.db_password
  db_subnet_group_name   = aws_db_subnet_group.apexcare_db_subnet_group.name
  vpc_security_group_ids = [aws_security_group.rds_sg.id]
  skip_final_snapshot    = true
  publicly_accessible    = false

  tags = {
    Name = "apexcare-postgres-cluster"
  }
}

# ------------------------------------------------------------------------------
# 4. Application Load Balancer (ALB)
# ------------------------------------------------------------------------------
resource "aws_lb" "apexcare_alb" {
  name               = "apexcare-alb-${var.environment}"
  internal           = false
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb_sg.id]
  subnets            = aws_subnet.public[*].id

  tags = {
    Name = "apexcare-public-alb"
  }
}

resource "aws_lb_target_group" "gateway_tg" {
  name        = "apexcare-gateway-tg-${var.environment}"
  port        = var.gateway_container_port
  protocol    = "HTTP"
  vpc_id      = aws_vpc.apexcare_vpc.id
  target_type = "ip"

  health_check {
    healthy_threshold   = 3
    unhealthy_threshold = 3
    timeout             = 5
    interval            = 30
    path                = "/actuator/health"
    matcher             = "200"
  }

  tags = {
    Name = "apexcare-gateway-tg"
  }
}

resource "aws_lb_listener" "http_listener" {
  load_balancer_arn = aws_lb.apexcare_alb.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.gateway_tg.arn
  }
}

# ------------------------------------------------------------------------------
# 5. ECS Fargate Cluster & Task Definition
# ------------------------------------------------------------------------------
resource "aws_ecs_cluster" "apexcare_cluster" {
  name = "apexcare-microservices-cluster-${var.environment}"

  setting {
    name  = "containerInsights"
    value = "enabled"
  }

  tags = {
    Name = "apexcare-ecs-cluster"
  }
}
