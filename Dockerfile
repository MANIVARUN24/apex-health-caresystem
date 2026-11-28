# Multi-stage Docker build for ApexCare API Gateway & Portal
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /workspace

# Copy root pom and module poms
COPY pom.xml ./
COPY eureka-server/pom.xml eureka-server/
COPY api-gateway/pom.xml api-gateway/
COPY auth-service/pom.xml auth-service/
COPY patient-service/pom.xml patient-service/
COPY appointment-service/pom.xml appointment-service/
COPY billing-service/pom.xml billing-service/

# Copy api-gateway source
COPY api-gateway/src api-gateway/src

# Package api-gateway
RUN mvn -B -q -pl api-gateway -am -DskipTests clean package

# Runtime stage
FROM eclipse-temurin:17-jre
WORKDIR /app

RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/* && \
    groupadd -r appgroup && useradd -r -g appgroup -d /app -s /sbin/nologin appuser && \
    chown -R appuser:appgroup /app

USER appuser

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENV SERVER_PORT=10000

COPY --from=builder /workspace/api-gateway/target/*.jar app.jar

EXPOSE 10000
ENTRYPOINT ["java", "-Dserver.port=10000", "-jar", "app.jar"]
