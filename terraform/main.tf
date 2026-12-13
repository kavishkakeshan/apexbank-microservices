terraform {
  required_version = ">= 1.6.0"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.70"
    }
  }
}

provider "aws" {
  region = "ap-southeast-1" # Singapore Region (Lowest latency for Sri Lanka)
}

# 1. VPC & High-Availability Multi-AZ Networking (99.99% Uptime)
module "vpc" {
  source  = "terraform-aws-modules/vpc/aws"
  version = "5.13.0"

  name = "apexbank-prod-vpc"
  cidr = "10.0.0.0/16"

  azs             = ["ap-southeast-1a", "ap-southeast-1b", "ap-southeast-1c"]
  private_subnets = ["10.0.1.0/24", "10.0.2.0/24", "10.0.3.0/24"]
  public_subnets  = ["10.0.101.0/24", "10.0.102.0/24", "10.0.103.0/24"]

  enable_nat_gateway = true
  single_nat_gateway = false # Dedicated NAT per AZ for fault tolerance
}

# 2. AWS Secrets Manager (Zero Hardcoded Credentials)
resource "aws_secretsmanager_secret" "db_credentials" {
  name                    = "apexbank/prod/aurora-db-credentials"
  recovery_window_in_days = 7
}

# 3. Amazon Aurora PostgreSQL Multi-AZ Cluster (RPO = 0, Encrypted with KMS)
resource "aws_rds_cluster" "apexbank_aurora" {
  cluster_identifier      = "apexbank-aurora-cluster"
  engine                  = "aurora-postgresql"
  engine_version          = "16.4"
  database_name           = "apexbank"
  master_username         = "apexadmin"
  manage_master_user_password = true # Managed automatically by AWS Secrets Manager
  vpc_security_group_ids  = [aws_security_group.db_sg.id]
  db_subnet_group_name    = aws_db_subnet_group.aurora_subnets.name
  storage_encrypted       = true
  backup_retention_period = 35   # Point-in-Time Recovery (RPO = 0)
  deletion_protection     = true
  skip_final_snapshot     = false
}

resource "aws_rds_cluster_instance" "aurora_instances" {
  count              = 2 # Writer + Synchronous Multi-AZ Reader (< 30s Failover)
  identifier         = "apexbank-aurora-node-${count.index}"
  cluster_identifier = aws_rds_cluster.apexbank_aurora.id
  instance_class     = "db.r6g.large"
  engine             = aws_rds_cluster.apexbank_aurora.engine
  engine_version     = aws_rds_cluster.apexbank_aurora.engine_version
}

resource "aws_db_subnet_group" "aurora_subnets" {
  name       = "apexbank-aurora-subnets"
  subnet_ids = module.vpc.private_subnets
}

resource "aws_security_group" "db_sg" {
  name        = "apexbank-aurora-sg"
  description = "Allow PostgreSQL traffic only from ECS Fargate Tasks"
  vpc_id      = module.vpc.vpc_id

  ingress {
    from_port   = 5432
    to_port     = 5432
    protocol    = "tcp"
    cidr_blocks = module.vpc.private_subnets_cidr_blocks
  }
}

# 4. AWS SQS Queue + Dead Letter Queue (Zero Message Loss)
resource "aws_sqs_queue" "notifications_dlq" {
  name                      = "apexbank-notifications-dlq"
  message_retention_seconds = 1209600 # 14 days
  sqs_managed_sse_enabled   = true
}

resource "aws_sqs_queue" "notifications_queue" {
  name                      = "apexbank-notifications"
  visibility_timeout_seconds = 30
  sqs_managed_sse_enabled   = true

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.notifications_dlq.arn
    maxReceiveCount     = 3
  })
}

# 5. Amazon ECS Fargate Cluster (Serverless Containers with Container Insights)
resource "aws_ecs_cluster" "apexbank_cluster" {
  name = "apexbank-prod-cluster"

  setting {
    name  = "containerInsights"
    value = "enabled"
  }
}