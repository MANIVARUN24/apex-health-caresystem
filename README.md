# ApexCare Health Systems - Enterprise Microservices Platform

[![Live Render Deployment](https://img.shields.io/badge/Render-Live%20Deployment-46E3B7?style=for-the-badge&logo=render&logoColor=white)](https://apex-health-caresystem.onrender.com)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.0-6DB33F?style=for-the-badge&logo=spring&logoColor=white)](https://spring.io/projects/spring-cloud)
[![Docker](https://img.shields.io/badge/Docker-Enabled-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)
[![Terraform](https://img.shields.io/badge/Terraform-IaC%20Ready-7B42BC?style=for-the-badge&logo=terraform&logoColor=white)](https://www.terraform.io/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16%20%7C%2017-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)

ApexCare is a production-grade, distributed Healthcare Management platform built with Spring Boot 3, Spring Cloud 2023, PostgreSQL (Database-per-Service), Netflix Eureka, Spring Cloud Gateway, OpenFeign, Resilience4j, Docker, and Terraform.

---

## 🌟 Live Cloud Deployment
- **Production URL**: [https://apex-health-caresystem.onrender.com](https://apex-health-caresystem.onrender.com)
- **Local Gateway**: `http://localhost:8080/`
- **Eureka Registry Dashboard**: `http://localhost:8761/`

---

## 1. Architecture Overview

```mermaid
flowchart TD
    Client["Client / Postman / Browser UI"] -->|Port 8080 / HTTPS| GW["API Gateway (Reactive Netty)"]
    GW -->|Validate JWT, Correlation ID, CORS| Eureka["Eureka Discovery Server (:8761)"]
    
    subgraph "Core Microservices Domain"
        GW -->|/auth/**| Auth["Auth Service (:8081)"]
        GW -->|/api/patients/**| Patient["Patient Service (x2 Replicas: 8082, 8092)"]
        GW -->|/api/appointments/**| Appt["Appointment Service (:8083)"]
        GW -->|/api/bills/**| Bill["Billing Service (x2 Replicas: 8084, 8094)"]
        GW -->|/api/notifications/**| Appt
        
        Appt -->|Feign: checkPatientExists| Patient
        Appt -->|Feign: generateBill on Complete| Bill
        Bill -->|Feign: getPatientById for PatientName| Patient
    end

    subgraph "Advanced Clinical Engines"
        Appt --> PrescEngine["💊 Digital Prescription Engine"]
        Appt --> NotifEngine["🔔 Smart Notification & Reminder Engine"]
    end

    subgraph "Data Storage Tier (Database-per-Service)"
        Auth --> AuthDB[("PostgreSQL: auth_db")]
        Patient --> PatientDB[("PostgreSQL: patient_db")]
        Appt --> ApptDB[("PostgreSQL: appointment_db")]
        Bill --> BillDB[("PostgreSQL: billing_db")]
    end
```

---

## 2. Service Responsibilities & Topology

| Service Name | Description | Framework / Stack | Internal Port | Local Port |
| :--- | :--- | :--- | :---: | :---: |
| **eureka-server** | Service registry and discovery with self-preservation disabled | Spring Cloud Netflix Eureka | `8761` | `8761` |
| **api-gateway** | Reactive entry gateway, JWT verification, logging, CORS, load balancing | Spring Cloud Gateway (Reactive) | `8080` | `8080` |
| **auth-service** | User registration, authentication, RBAC, HMAC-SHA256 JWT tokens | Spring Boot Web + Security + JPA | `8081` | `8081` |
| **patient-service** | Patient records lifecycle, validation, duplicate phone checks | Spring Boot Web + JPA (2 Replicas) | `8082` | `8082`, `8092` |
| **appointment-service** | Slot bookings, concurrency lock, prescriptions & smart notifications | Spring Boot Web + JPA + OpenFeign | `8083` | `8083` |
| **billing-service** | Invoice generation, financial arithmetic, fee calculations, payments | Spring Boot Web + JPA (2 Replicas) | `8084` | `8084`, `8094` |

---

## 3. Database-per-Service Architecture

Each service manages its own isolated PostgreSQL database schema to maintain bounded contexts and prevent cross-database coupling:

| Database Name | Owner Service | Primary Entities | Key Constraints & Invariants |
| :--- | :--- | :--- | :--- |
| `auth_db` | `auth-service` | `users` | Unique `username`, Salted BCrypt encoded passwords |
| `patient_db` | `patient-service` | `patients` | Unique `phone`, regex validation `^\+?[0-9]{7,15}$` |
| `appointment_db` | `appointment-service` | `appointments`, `doctors`, `prescriptions`, `notifications` | Overlap constraint, pessimistic locking on doctor slot, FK linkages |
| `billing_db` | `billing-service` | `bills` | Unique `bill_number`, unique `appointment_id`, `BigDecimal` arithmetic |

---

## 4. API Endpoints Reference

All endpoints are accessed through the API Gateway at `http://localhost:8080` or `https://apex-health-caresystem.onrender.com`:

### Authentication (`/auth/**`)
- `POST /auth/register` - Register a new user (`ADMIN`, `DOCTOR`, `RECEPTIONIST`, `BILLING_STAFF`)
- `POST /auth/login` - Authenticate credentials and receive HMAC-SHA256 JWT token
- `GET /auth/validate` - Validate JWT token authenticity

### Patients (`/api/patients/**`)
- `POST /api/patients` - Register a new patient (`ADMIN`, `RECEPTIONIST`)
- `GET /api/patients` - List all patients (`ADMIN`, `DOCTOR`, `RECEPTIONIST`, `BILLING_STAFF`)
- `GET /api/patients/{id}` - Get patient details (Injects `X-Served-By` header)
- `PUT /api/patients/{id}` - Update patient records
- `DELETE /api/patients/{id}` - Delete patient (`ADMIN` only)
- `GET /api/patients/{id}/exists` - Inter-service endpoint verifying patient existence

### Doctors & Availability (`/api/doctors/**`)
- `GET /api/doctors` - List all active doctors
- `GET /api/doctors/{id}` - Get doctor details by ID
- `POST /api/doctors` - Add a new doctor (`ADMIN` only)
- `GET /api/doctors/{id}/availability?date=YYYY-MM-DD` - Query time-slot availability

### Appointments & Digital Prescriptions (`/api/appointments/**`)
- `POST /api/appointments` - Book a slot (`DOCTOR`, `RECEPTIONIST`, `ADMIN`) - *Triggers booking notification*
- `GET /api/appointments/{id}` - Retrieve appointment details
- `GET /api/appointments/doctor/{doctorId}` - List doctor's appointments
- `GET /api/appointments/patient/{patientId}` - List patient's appointments
- `PUT /api/appointments/{id}/complete` - Mark appointment complete (triggers bill creation)
- `PUT /api/appointments/{id}/cancel` - Cancel appointment - *Triggers cancellation notification*
- `POST /api/appointments/{id}/prescriptions` - Issue digital prescription with medications (`DOCTOR`, `ADMIN`)
- `GET /api/appointments/{id}/prescriptions` - Get appointment prescriptions (`DOCTOR`, `ADMIN`, `PATIENT`)

### Smart Notifications (`/api/notifications/**`)
- `GET /api/notifications/patient/{patientId}` - Retrieve all notifications for a patient
- `GET /api/notifications/patient/{patientId}/unread` - Retrieve pending unread notifications
- `PATCH /api/notifications/{id}/read` - Acknowledge and mark notification as read

### Billing & Payments (`/api/bills/**`)
- `POST /api/bills/generate` - Generate bill from appointment
- `GET /api/bills/{id}` - Get bill by ID
- `GET /api/bills/appointment/{appointmentId}` - Get bill by appointment ID
- `GET /api/bills/patient/{patientId}` - List patient bills
- `POST /api/bills/{id}/pay` - Process bill payment (`BILLING_STAFF`, `ADMIN`)

---

## 5. Security & JWT Flow

```mermaid
sequenceDiagram
    autonumber
    Client ->> Gateway: POST /auth/login (username, password)
    Gateway ->> Auth: Route to Auth Service
    Auth -->> Client: JWT Token (Role, Username, Claims)
    
    Client ->> Gateway: Request with Header "Authorization: Bearer <token>"
    Gateway ->> Gateway: Validate Signature with JWT_SECRET
    Gateway ->> Gateway: Extract Username & Role Claims
    Gateway ->> Downstream: Forward request + "X-User-Name" + "X-User-Role"
    Downstream ->> Downstream: @PreAuthorize role authorization
    Downstream -->> Gateway: Response (includes "X-Served-By")
    Gateway -->> Client: Final Response (includes "X-Correlation-Id")
```

---

## 6. Docker Configuration & Deployment

### Local Multi-Container Fleet (`docker-compose.yml`)
The platform includes a complete containerized stack running all microservices, multi-instance replicas, and PostgreSQL:
```powershell
# Build and launch all services in detached mode
docker compose up --build -d

# Check running container health status
docker compose ps

# Tail service logs
docker compose logs -f api-gateway
```

### Production Cloud Containerization (`Dockerfile`)
The root `Dockerfile` provides a production-grade multi-stage build packaging the gateway and frontend assets for Render and cloud container runtimes.

---

## 7. Cloud Infrastructure as Code (Terraform)

Located in the [`terraform/`](terraform/) directory:
- **VPC & Subnets**: Multi-AZ network isolation with public and private subnets.
- **Security Groups**: Granular defense-in-depth firewall rules for ALB, ECS microservices, and RDS.
- **AWS RDS**: Managed PostgreSQL database instance.
- **AWS ECS Fargate & ALB**: High-availability serverless container deployment and health monitoring.

```bash
cd terraform
terraform init
terraform plan
terraform apply
```

---

## 8. Postman API Documentation & Test Suites

The [`postman/`](postman/) directory contains ready-to-import API collections and environments:
- **`ApexCare.postman_collection.json`**: Comprehensive test collection covering all positive workflows, RBAC authorizations, digital prescriptions, smart notifications, and negative test cases (`400`, `401`, `403`, `404`, `409`).
- **`ApexCare_Render_Cloud.postman_environment.json`**: Pre-configured environment targeting the live cloud Render deployment.

---

## 9. Automated Testing & Code Coverage (JaCoCo)

The platform contains 67+ automated tests including unit tests, `@WebMvcTest` slices, `@DataJpaTest` repository tests, Feign integration tests, and multi-threaded concurrency tests.

```powershell
mvn clean test
```

| Service Module | Line Coverage % | Focus Areas |
| :--- | :---: | :--- |
| **api-gateway** | **89.02%** | JWT global filter, header propagation, correlation logging |
| **billing-service** | **61.80%** | Financial arithmetic, invoice generation, discount calculation |
| **patient-service** | **55.32%** | Patient validation, duplicate phone check, CRUD operations |
| **appointment-service** | **55.01%** | Slot overlap validation, pessimistic locks, prescription & notifications |
| **auth-service** | **38.83%** | BCrypt password hashing, token issue and claims validation |

---

## 10. Team Roles & Individual Contributions

| Team Member | Role | Core Contributions | Commits & Modules |
| :--- | :--- | :--- | :--- |
| **Mani Varun** (Lead) | Microservices Architect & Backend Lead | Service Discovery, API Gateway, JWT Security, Prescription Engine, Render Cloud Deployment | `ec3764e`, `ecf718b`, `4175306`, `6e314ac`, `14745f2` |
| **Team Member 2** | Patient & Auth Service Specialist | Patient lifecycle CRUD, validation constraints, BCrypt user authentication & roles | `3f02e80`, `c659fa5` |
| **Team Member 3** | Scheduling & Billing Specialist | Appointment concurrency, slot overlap validation, OpenFeign billing RPC & arithmetic | `3f02e80`, `5ffd0bf` |
| **Team Member 4** | DevOps & Quality Assurance Specialist | Docker compose clustering, Terraform IaC, Postman test suites, JaCoCo coverage | `c659fa5`, `5ffd0bf` |
