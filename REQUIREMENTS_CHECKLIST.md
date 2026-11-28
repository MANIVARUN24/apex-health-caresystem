# ApexCare Health Platform: Requirements Traceability Checklist

This matrix maps every architectural, functional, security, testing, and deployment requirement to the exact file and class in the codebase.

---

## 1. Security & Authentication (JWT + RBAC)

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **JWT Generation & Claims** | Issue signed HMAC-SHA256 JWT tokens with role, username, and expiration | [`auth-service/src/main/java/com/apexcare/auth/security/JwtUtil.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/main/java/com/apexcare/auth/security/JwtUtil.java) |
| **User Entity & Roles** | User model supporting `ADMIN`, `DOCTOR`, `RECEPTIONIST`, `BILLING_STAFF` | [`auth-service/src/main/java/com/apexcare/auth/entity/User.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/main/java/com/apexcare/auth/entity/User.java)<br>[`auth-service/src/main/java/com/apexcare/auth/entity/Role.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/main/java/com/apexcare/auth/entity/Role.java) |
| **Password Encoding** | BCrypt password hashing for stored credentials | [`auth-service/src/main/java/com/apexcare/auth/config/SecurityConfig.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/main/java/com/apexcare/auth/config/SecurityConfig.java) |
| **Default User Seeding** | Pre-seeding admin, doctor, receptionist, and billing staff users | [`auth-service/src/main/java/com/apexcare/auth/config/DataInitializer.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/main/java/com/apexcare/auth/config/DataInitializer.java) |
| **Downstream Role Security** | Method-level security via `@PreAuthorize("hasRole(...)")` and `@EnableMethodSecurity` | [`patient-service/.../PatientSecurityConfig.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/src/main/java/com/apexcare/patient/config/PatientSecurityConfig.java)<br>[`appointment-service/.../AppointmentSecurityConfig.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/config/AppointmentSecurityConfig.java)<br>[`billing-service/.../BillingSecurityConfig.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/config/BillingSecurityConfig.java) |

---

## 2. API Gateway & Edge Routing

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Reactive Netty Routing** | Spring Cloud Gateway routes with `lb://` URI schemes | [`api-gateway/src/main/resources/application.yml`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/src/main/resources/application.yml) |
| **JWT Authentication Filter** | Global filter validating JWT on all non-auth endpoints, rejecting 401 | [`api-gateway/.../AuthenticationGlobalFilter.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/src/main/java/com/apexcare/gateway/filter/AuthenticationGlobalFilter.java) |
| **Header Propagation** | Downstream propagation of `Authorization`, `X-User-Name`, `X-User-Role` | [`api-gateway/.../AuthenticationGlobalFilter.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/src/main/java/com/apexcare/gateway/filter/AuthenticationGlobalFilter.java) |
| **Correlation ID Tracking** | Generating/propagating `X-Correlation-Id` across requests & response headers | [`api-gateway/.../CorrelationLoggingGlobalFilter.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/src/main/java/com/apexcare/gateway/filter/CorrelationLoggingGlobalFilter.java) |
| **CORS Configuration** | Gateway global CORS for cross-origin client integration | [`api-gateway/src/main/resources/application.yml`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/src/main/resources/application.yml) |

---

## 3. Microservices Domain Modules

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Patient Management** | CRUD operations, regex phone validation, duplicate phone conflict (409) | [`patient-service/.../PatientController.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/src/main/java/com/apexcare/patient/controller/PatientController.java)<br>[`patient-service/.../PatientService.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/src/main/java/com/apexcare/patient/service/PatientService.java) |
| **Doctor Availability** | Doctor schedule, availability calculation, default 5 doctors seeded | [`appointment-service/.../DoctorController.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/controller/DoctorController.java)<br>[`appointment-service/.../DoctorDataInitializer.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/config/DoctorDataInitializer.java) |
| **Appointment Booking & Overlap** | Slot validation, touching boundaries allowed, overlap check (409) | [`appointment-service/.../AppointmentService.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/service/AppointmentService.java)<br>[`appointment-service/.../AppointmentValidator.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/service/AppointmentValidator.java)<br>[`appointment-service/.../AppointmentRepository.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/repository/AppointmentRepository.java) |
| **Pessimistic Concurrency Control** | Prevent race conditions during concurrent bookings on same doctor/slot | [`appointment-service/.../DoctorRepository.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/repository/DoctorRepository.java) (`@Lock(PESSIMISTIC_WRITE)`) |
| **Financial Arithmetic & Invoicing** | Exact calculation using `BigDecimal` (rounding `HALF_UP`), discounts, taxes | [`billing-service/.../BillingCalculator.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/service/BillingCalculator.java)<br>[`billing-service/.../BillingService.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/service/BillingService.java) |

---

## 4. Inter-Service Communication (OpenFeign + Circuit Breakers)

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Appointment -> Patient Validation** | Feign client checking patient exists prior to booking slot | [`appointment-service/.../PatientClient.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/client/PatientClient.java)<br>[`appointment-service/.../PatientClientFallbackFactory.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/client/PatientClientFallbackFactory.java) |
| **Appointment -> Billing Creation** | Triggering bill generation automatically upon appointment completion | [`appointment-service/.../BillingClient.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/client/BillingClient.java)<br>[`appointment-service/.../BillingClientFallbackFactory.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/client/BillingClientFallbackFactory.java) |
| **Billing -> Patient Name Enrichment** | Feign client retrieving patient details to populate `patientName` on bill | [`billing-service/.../PatientClient.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/client/PatientClient.java)<br>[`billing-service/.../PatientClientFallbackFactory.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/client/PatientClientFallbackFactory.java) |
| **Feign JWT Header Interception** | Propagate `Authorization` header on all outbound Feign calls | [`appointment-service/.../FeignClientInterceptor.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/main/java/com/apexcare/appointment/config/FeignClientInterceptor.java)<br>[`billing-service/.../FeignClientInterceptor.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/config/FeignClientInterceptor.java) |

---

## 5. Service Discovery, Load Balancing & Actuators

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Eureka Server Discovery** | Eureka Server with self-preservation disabled for fast failover | [`eureka-server/.../EurekaServerApplication.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/eureka-server/src/main/java/com/apexcare/eureka/EurekaServerApplication.java)<br>[`eureka-server/src/main/resources/application.yml`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/eureka-server/src/main/resources/application.yml) |
| **Eureka Health Endpoints** | Actuator `/actuator/health` exposed across all services | All `pom.xml` (`spring-boot-starter-actuator`) |
| **Instance Replication** | Unique instance registration with `${spring.application.name}:${random.value}` | All `application-docker.yml` & `application.yml` |
| **Load Balancing Identification** | `X-Served-By` response header returning container `HOSTNAME` / port | [`patient-service/.../ServerPortHeaderFilter.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/src/main/java/com/apexcare/patient/config/ServerPortHeaderFilter.java)<br>[`billing-service/.../ServerPortHeaderFilter.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/main/java/com/apexcare/billing/config/ServerPortHeaderFilter.java) |

---

## 6. Containerization & Orchestration

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Root `.dockerignore`** | Ignore `.env`, `.git`, `**/target`, IDE files, preserving secrets | [`.dockerignore`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/.dockerignore) |
| **Multi-Stage Service Dockerfiles** | Layer-cached Maven build + non-root JRE runtime with `curl` | [`eureka-server/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/eureka-server/Dockerfile)<br>[`api-gateway/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/api-gateway/Dockerfile)<br>[`auth-service/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/Dockerfile)<br>[`patient-service/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/Dockerfile)<br>[`appointment-service/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/Dockerfile)<br>[`billing-service/Dockerfile`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/Dockerfile) |
| **Docker Compose Fleet** | Full composition, postgres on 5433:5432, 2 replicas each for patient & billing | [`docker-compose.yml`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/docker-compose.yml) |
| **Multi-Database Init Script** | PostgreSQL multi-database schema provisioner (`auth_db`, `patient_db`, etc.) | [`db/init.sql`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/db/init.sql) |

---

## 7. Testing & Verification Suites

| Requirement | Description | Implementing File / Class |
| :--- | :--- | :--- |
| **Unit Testing** | Billing edge cases, boundary overlap calculations, JWT validation | [`billing-service/.../BillingCalculatorTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/test/java/com/apexcare/billing/service/BillingCalculatorTest.java)<br>[`appointment-service/.../AppointmentValidatorOverlapTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/test/java/com/apexcare/appointment/service/AppointmentValidatorOverlapTest.java)<br>[`auth-service/.../JwtUtilUnitTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/test/java/com/apexcare/auth/security/JwtUtilUnitTest.java) |
| **Controller Slice Tests** | `@WebMvcTest` + MockMvc validating RBAC, 401, 403, 400 validation | [`auth-service/.../AuthControllerTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/auth-service/src/test/java/com/apexcare/auth/controller/AuthControllerTest.java)<br>[`patient-service/.../PatientControllerTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/patient-service/src/test/java/com/apexcare/patient/controller/PatientControllerTest.java)<br>[`appointment-service/.../AppointmentControllerTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/test/java/com/apexcare/appointment/controller/AppointmentControllerTest.java)<br>[`billing-service/.../BillingControllerTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/test/java/com/apexcare/billing/controller/BillingControllerTest.java) |
| **DataJpa Repository Tests** | `@DataJpaTest` testing overlapping appointment queries & H2 PostgreSQL mode | [`appointment-service/.../AppointmentRepositoryDataJpaTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/test/java/com/apexcare/appointment/repository/AppointmentRepositoryDataJpaTest.java) |
| **Integration Workflows** | Mocked Feign workflows verifying booking, complete, auto-billing | [`appointment-service/.../AppointmentBookingFlowIntegrationTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/test/java/com/apexcare/appointment/integration/AppointmentBookingFlowIntegrationTest.java)<br>[`billing-service/.../BillingServiceIntegrationTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/billing-service/src/test/java/com/apexcare/billing/service/BillingServiceIntegrationTest.java) |
| **Concurrency Lock Tests** | Multithreaded `CountDownLatch` double-booking race condition validation | [`appointment-service/.../AppointmentConcurrencyIntegrationTest.java`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/appointment-service/src/test/java/com/apexcare/appointment/integration/AppointmentConcurrencyIntegrationTest.java) |
| **Automated Smoke Test** | Full 10-step repeatable PowerShell integration test suite | [`smoke-test.ps1`](file:///c:/Users/maniv/Downloads/soa-apex-health%20care/smoke-test.ps1) |
