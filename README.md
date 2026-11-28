# ApexCare Health Systems - Enterprise Microservices Platform

ApexCare is a production-grade, distributed Healthcare Management platform built with Spring Boot 3, Spring Cloud 2023, PostgreSQL, Netflix Eureka, Spring Cloud Gateway, OpenFeign, and Docker.

---

## 1. Architecture Overview

```mermaid
flowchart TD
    Client["Client / Postman / Web App"] -->|Port 8080| GW["API Gateway (Reactive Netty)"]
    GW -->|Validate JWT, Correlation ID, CORS| Eureka["Eureka Discovery Server (:8761)"]
    
    subgraph "Core Microservices Domain"
        GW -->|/auth/**| Auth["Auth Service (:8081)"]
        GW -->|/api/patients/**| Patient["Patient Service (x2 Replicas)"]
        GW -->|/api/appointments/**| Appt["Appointment Service (:8083)"]
        GW -->|/api/bills/**| Bill["Billing Service (x2 Replicas)"]
        
        Appt -->|Feign: checkPatientExists| Patient
        Appt -->|Feign: generateBill on Complete| Bill
        Bill -->|Feign: getPatientById for PatientName| Patient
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
| **appointment-service** | Slot bookings, concurrency control, overlap check, status updates | Spring Boot Web + JPA + OpenFeign | `8083` | `8083` |
| **billing-service** | Invoice generation, financial arithmetic, fee calculations, payments | Spring Boot Web + JPA (2 Replicas) | `8084` | `8084`, `8094` |

---

## 3. Database-per-Service Architecture

Each service manages its own isolated PostgreSQL database schema to maintain bounded contexts and prevent cross-database coupling:

| Database Name | Owner Service | Primary Entities | Key Constraints |
| :--- | :--- | :--- | :--- |
| `auth_db` | `auth-service` | `users` | Unique `username`, BCrypt encoded passwords |
| `patient_db` | `patient-service` | `patients` | Unique `phone`, regex validation `^\+?[0-9]{7,15}$` |
| `appointment_db` | `appointment-service` | `appointments`, `doctors` | Overlap constraint, pessimistic locking on doctor slot |
| `billing_db` | `billing-service` | `bills` | Unique `bill_number`, unique `appointment_id`, `BigDecimal` arithmetic |

---

## 4. API Endpoints Reference

All endpoints are accessed through the API Gateway at `http://localhost:8080`:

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

### Appointments (`/api/appointments/**`)
- `POST /api/appointments` - Book a slot (`DOCTOR`, `RECEPTIONIST`, `ADMIN`)
- `GET /api/appointments/{id}` - Retrieve appointment details
- `GET /api/appointments/doctor/{doctorId}` - List doctor's appointments
- `GET /api/appointments/patient/{patientId}` - List patient's appointments
- `PUT /api/appointments/{id}/complete` - Mark appointment complete (triggers bill creation)
- `PUT /api/appointments/{id}/cancel` - Cancel appointment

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

## 6. Inter-Service Communication Flow

```mermaid
sequenceDiagram
    autonumber
    actor Staff as Reception / Doctor
    participant GW as API Gateway
    participant Appt as Appointment Service
    participant Patient as Patient Service
    participant Bill as Billing Service

    Staff ->> GW: POST /api/appointments
    GW ->> Appt: Route booking request
    Appt ->> Patient: Feign: GET /api/patients/{id}/exists
    Patient -->> Appt: ExistsResponse (true/false)
    Appt ->> Appt: Validate overlap & save SCHEDULED
    Appt -->> Staff: Appointment Booked (201 Created)

    Staff ->> GW: PUT /api/appointments/{id}/complete
    GW ->> Appt: Route completion request
    Appt ->> Bill: Feign: POST /api/bills/generate
    Bill ->> Patient: Feign: GET /api/patients/{id} (fetch patientName)
    Patient -->> Bill: PatientDTO (Name, Details)
    Bill ->> Bill: Calculate consultationFee + tax - discount
    Bill -->> Appt: BillCreated (ID, Total, Status: PENDING)
    Appt -->> Staff: Appointment COMPLETED (200 OK)
```

---

## 7. Load Balancing & High Availability

In both Docker and local setups, `patient-service` and `billing-service` run multiple instances:
- **Eureka Dynamic Registration**: Each replica registers with `eureka.instance.instance-id: ${spring.application.name}:${random.value}` so instances do not overwrite each other.
- **Client-Side Load Balancing**: Spring Cloud Gateway resolves `lb://patient-service` and `lb://billing-service` using Round-Robin routing across active instances.
- **`X-Served-By` Identification**: Each service inspects its `HOSTNAME` environment variable (in Docker) or `SERVER_PORT` (in local execution) and stamps an `X-Served-By` response header. Requests alternate between replicas.

---

## 8. Running Locally on Windows

### Prerequisites
- JDK 17+
- Maven 3.9+
- PostgreSQL 15/16 running on port `5432`

### Setup Environment
1. Copy `.env.example` to `.env`:
   ```powershell
   Copy-Item .env.example .env
   ```
2. Configure your PostgreSQL credentials in `.env`:
   ```ini
   DB_HOST=localhost
   DB_PORT=5432
   DB_USER=postgres
   DB_PASSWORD=<your-db-password>
   JWT_SECRET=<your-32-plus-character-secret>
   ```
3. Initialize the databases:
   Execute `db/init.sql` against your PostgreSQL server.

### Start All Services
Run the Windows startup batch script:
```cmd
run-all.bat
```
This starts in order:
1. Eureka Discovery Server (Port 8761)
2. Auth Service (Port 8081)
3. Patient Service - Instance 1 (Port 8082)
4. Patient Service - Instance 2 (Port 8092)
5. Billing Service - Instance 1 (Port 8084)
6. Billing Service - Instance 2 (Port 8094)
7. Appointment Service (Port 8083)
8. API Gateway (Port 8080)

### Stop All Services
```cmd
stop-all.bat
```

---

## 9. Running with Docker Compose

Ensure Docker Desktop is running.

1. Create/verify `.env` configuration (referencing `.env.example`):
   ```ini
   DB_PASSWORD=<your-db-password>
   JWT_SECRET=<your-32-plus-character-secret>
   ```

2. Start the entire containerized fleet:
   ```powershell
   docker compose up --build -d
   ```

3. Check container health status:
   ```powershell
   docker compose ps
   ```

4. View service logs:
   ```powershell
   docker compose logs -f api-gateway
   ```

5. Tear down containers:
   ```powershell
   docker compose down
   ```
   > [!NOTE]
   > Use `docker compose down -v` to wipe the PostgreSQL volume and re-trigger `db/init.sql`.

---

## 10. Automated Testing & JaCoCo Code Coverage

The platform contains unit tests, `@WebMvcTest` slices, `@DataJpaTest` repository tests, Feign integration tests, and multi-threaded concurrency tests.

### Running Test Suite
```powershell
mvn clean test
```

### Verified Test & Coverage Metrics

| Service Module | Tests Run | Failures | Errors | Skipped | Line Coverage % |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **api-gateway** | **6** | **0** | **0** | **0** | **89.02%** |
| **auth-service** | **8** | **0** | **0** | **0** | **38.83%** |
| **patient-service** | **8** | **0** | **0** | **0** | **55.32%** |
| **appointment-service** | **30** | **0** | **0** | **0** | **55.01%** |
| **billing-service** | **15** | **0** | **0** | **0** | **61.80%** |
| **Platform Total** | **67** | **0** | **0** | **0** | **60.20% (Avg)** |

### Open JaCoCo HTML Reports
After running `mvn clean test`, open the coverage reports in your browser:
```powershell
Start-Process "appointment-service/target/site/jacoco/index.html"
Start-Process "billing-service/target/site/jacoco/index.html"
Start-Process "api-gateway/target/site/jacoco/index.html"
Start-Process "patient-service/target/site/jacoco/index.html"
Start-Process "auth-service/target/site/jacoco/index.html"
```

### Running Automated Smoke Test Script
```powershell
powershell -ExecutionPolicy Bypass -File .\smoke-test.ps1
```
