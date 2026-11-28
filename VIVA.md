# ApexCare Platform: Technical Viva & Architecture Q&A

This guide contains 15 detailed architectural and technical interview/viva questions and answers covering the design choices, patterns, and implementation details of the ApexCare microservices platform.

---

### Q1: Explain the end-to-end JWT authentication and authorization flow in ApexCare.
**Answer:**
1. **Token Issuance**: The client sends credentials (`username`, `password`) to `POST /auth/login`. `auth-service` validates credentials against PostgreSQL with `BCryptPasswordEncoder`. Upon success, `JwtUtil` builds an HMAC-SHA256 signed token containing `sub` (username), `role` (`ADMIN`, `DOCTOR`, `RECEPTIONIST`, `BILLING_STAFF`), `iat` (issued at), and `exp` (1-hour expiration).
2. **Gateway Verification**: For all subsequent requests, `api-gateway` intercepts the call in `AuthenticationGlobalFilter`. It skips public paths (`/auth/login`, `/auth/register`, `/actuator/**`). For protected endpoints, it validates the token signature against `JWT_SECRET` and checks expiration.
3. **Header Mutation**: The gateway extracts the username and role and injects them into downstream HTTP request headers (`X-User-Name`, `X-User-Role`, `Authorization`).
4. **Downstream Enforcement**: Downstream services use a lightweight security filter (`JwtAuthenticationFilter`) that parses the claims and sets Spring Security's `SecurityContextHolder`. Method-level annotations like `@PreAuthorize("hasRole('ADMIN')")` enforce fine-grained RBAC.

---

### Q2: Why is the Database-per-Service pattern used, and what trade-offs does it introduce?
**Answer:**
- **Why**: Loose coupling, independent schema evolution, domain boundary enforcement (DDD), and independent scaling. No service can directly query or corrupt another service's tables (`auth_db`, `patient_db`, `appointment_db`, `billing_db`).
- **Trade-offs**: Cross-service transactions cannot use standard ACID two-phase commits. Instead, data consistency is achieved via REST/OpenFeign communication (or eventual consistency/Saga), and distributed queries require inter-service DTO composition (e.g. `billing-service` calling `patient-service` to enrich `patientName`).

---

### Q3: How does Service Discovery with Netflix Eureka work in this architecture?
**Answer:**
1. **Registration**: At startup, each microservice registers its metadata (service name, IP, port, health check URL) with `eureka-server` (`http://eureka-server:8761/eureka/`).
2. **Heartbeats**: Microservices send periodic heartbeats (every 30 seconds) to renew their leases.
3. **Registry Fetch & Client-Side Load Balancing**: The API Gateway and Feign clients periodically pull the Eureka registry and cache it locally. When routing to `lb://patient-service`, Spring Cloud Gateway picks an active instance from the cached list using client-side load balancing.
4. **Self-Preservation**: Disabled in development/docker (`enable-self-preservation: false`) to evict terminated instances promptly.

---

### Q4: How does Spring Cloud Gateway differ from Zuul 1.x or traditional Spring MVC?
**Answer:**
Spring Cloud Gateway is built on **Spring WebFlux, Project Reactor, and Netty** (non-blocking, event-driven reactive architecture), whereas Zuul 1.x and traditional Spring MVC use the thread-per-request blocking model (Tomcat). This enables Spring Cloud Gateway to handle thousands of concurrent client connections with very low memory footprint and high I/O throughput.

---

### Q5: How is Correlation ID tracking implemented across distributed requests?
**Answer:**
1. `CorrelationLoggingGlobalFilter` sits at highest precedence (`Ordered.HIGHEST_PRECEDENCE`) on the API Gateway.
2. If the incoming request has an `X-Correlation-Id` header, it is preserved; otherwise, a new `UUID.randomUUID().toString()` is generated.
3. The gateway mutates the downstream request with `X-Correlation-Id` and writes it to the client's HTTP response headers.
4. Downstream services and logs include the correlation ID to allow full distributed tracing across microservice boundaries.

---

### Q6: How is double-booking prevented when multiple users book the same doctor at the same slot simultaneously?
**Answer:**
We prevent race conditions through a two-tiered strategy:
1. **Pessimistic Locking**: In `appointment-service`, `DoctorRepository.findByIdForUpdate(doctorId)` executes `SELECT ... FOR UPDATE`, acquiring a database row-level lock on the doctor entity.
2. **Overlap Query**: Within the serialized transaction, `AppointmentRepository.countOverlappingAppointments(...)` verifies whether any existing `SCHEDULED` appointment overlaps the requested interval (`start < existingEnd AND end > existingStart`).
3. If an overlap exists, `AppointmentOverlapException` is thrown, producing an HTTP 409 Conflict. The database lock guarantees that concurrent requests for the same doctor execute serially.

---

### Q7: What are the edge cases in appointment overlap calculation and how are touching boundaries handled?
**Answer:**
- Standard interval overlap logic: `(newStart < existingEnd) AND (newEnd > existingStart)`.
- **Touching Boundaries**: If Appointment A is `10:00 - 10:30` and Appointment B is `10:30 - 11:00`, they are **allowed** because `newStart (10:30) < existingEnd (10:30)` is FALSE.
- **Rescheduling**: When rescheduling an existing appointment, the query includes an `excludeId` parameter so the appointment does not conflict with its own existing time slot.
- **Cancelled Appointments**: Appointments in `CANCELLED` status are excluded from the overlap count.

---

### Q8: Why is OpenFeign used for inter-service communication and how is authentication passed?
**Answer:**
- OpenFeign provides declarative REST client interfaces, removing boilerplate `RestTemplate` or `WebClient` code.
- **Authentication Propagation**: Feign does not forward headers automatically. We implemented `FeignClientInterceptor` implementing `RequestInterceptor`, which retrieves the current `Authorization` header from Spring's `RequestContextHolder` (`ServletRequestAttributes`) and injects it into the outbound Feign request.

---

### Q9: How do Feign Fallbacks and Resilience mechanisms work when a downstream service is down?
**Answer:**
- Each Feign client defines a `FallbackFactory` (e.g. `PatientClientFallbackFactory`, `BillingClientFallbackFactory`).
- If `patient-service` is unreachable or returns a 503/500, the fallback intercepts the exception:
  - `PatientClientFallbackFactory` returns an `ExistsResponse` or throws a clear `ServiceUnavailableException` rather than crashing the calling service.
  - `BillingClientFallbackFactory` logs a warning and allows graceful fallback handling.

---

### Q10: Why must financial calculations in `BillingCalculator` use `BigDecimal` instead of `double` or `float`?
**Answer:**
`double` and `float` use binary IEEE 754 floating-point arithmetic, which cannot represent decimal base-10 fractions (such as `0.1` or `0.01`) exactly, leading to cumulative rounding errors in financial transactions.
`BigDecimal` provides arbitrary-precision fixed-point arithmetic with explicit scale (e.g. 2 decimal places) and rounding modes (`RoundingMode.HALF_UP`), ensuring mathematical precision for invoices, discounts, and taxes.

---

### Q11: How do Spring Profiles (`application-docker.yml` vs `application-test.yml`) separate environments?
**Answer:**
- **Docker Profile (`application-docker.yml`)**: Configures PostgreSQL hosts (`jdbc:postgresql://postgres:5432/...`), Docker Eureka URL (`http://eureka-server:8761/eureka/`), and injects secrets dynamically from environment variables (`${DB_PASSWORD}`, `${JWT_SECRET}`).
- **Test Profile (`application-test.yml`)**: Uses an in-memory H2 database in PostgreSQL compatibility mode (`jdbc:h2:mem:...;MODE=PostgreSQL;LOCK_TIMEOUT=10000`), disables Eureka client registration (`eureka.client.enabled=false`), and uses a self-contained static test JWT secret.

---

### Q12: How are replicas load-balanced and how do we verify traffic distribution?
**Answer:**
- In Docker Compose, `patient-service` and `billing-service` are configured with `deploy.replicas: 2`.
- Each replica registers in Eureka with an instance ID `${spring.application.name}:${random.value}` so neither overwrites the other.
- The Spring Cloud Gateway uses client-side round-robin load balancing.
- `ServerPortHeaderFilter` inspects the container `HOSTNAME` environment variable (falling back to `SERVER_PORT` locally) and attaches the `X-Served-By` response header. Repeating requests to `GET /api/patients/{id}` shows the response header alternating between the container IDs.

---

### Q13: Why are multi-stage Docker builds used in this project?
**Answer:**
1. **Image Size & Security**: The build stage (`maven:3.9-eclipse-temurin-17`) contains the entire JDK, Maven runtime, compilers, and source code. The runtime stage (`eclipse-temurin:17-jre`) contains only the stripped JRE and the packaged `.jar`, reducing image size by hundreds of megabytes and minimizing the attack surface.
2. **Layer Caching**: Root `pom.xml` and module POMs are copied and resolved before the source code. Source code edits do not invalidate the cached dependency download layers.
3. **Non-Root Execution**: Running as `appuser:appgroup` prevents potential container breakout vulnerabilities.

---

### Q14: What is the purpose of `@WebMvcTest` versus `@SpringBootTest`?
**Answer:**
- **`@WebMvcTest`**: A slice test focusing exclusively on the Spring MVC web layer (Controllers, validation, converters, filters). It does not start the full application context or connect to the database, making it extremely fast. Service dependencies are mocked using `@MockBean`.
- **`@SpringBootTest`**: Starts the complete ApplicationContext with all beans, configs, JPA repositories, and embedded servers. Used for end-to-end flow tests, transaction validation, and concurrency integration tests.

---

### Q15: Why is `curl` installed in the JRE runtime container image?
**Answer:**
The runtime base image `eclipse-temurin:17-jre` is minimal and does not include `curl` by default. Docker Compose relies on HTTP health checks (`curl -f http://localhost:<port>/actuator/health`) to detect when services are ready before starting dependent containers (e.g. Gateway waiting for Eureka and PostgreSQL). Installing `curl` in the runtime stage enables container health checks without bundling unnecessary tools.
