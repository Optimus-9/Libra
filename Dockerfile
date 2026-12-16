# Stage 1: Build React + Vite frontend bundle
FROM node:22-alpine AS frontend-builder
WORKDIR /build/frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

# Stage 2: Verify Java 21 backend tests and package single runnable JAR with static frontend assets
FROM eclipse-temurin:21-jdk AS backend-builder
WORKDIR /build/backend

COPY backend/pom.xml backend/mvnw ./
COPY backend/.mvn ./.mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY backend/src ./src
COPY --from=frontend-builder /build/frontend/dist/ ./src/main/resources/static/

RUN ./mvnw -B clean package && cp target/libra-0.0.1-SNAPSHOT.jar /build/libra.jar

# Stage 3: Minimal Java 21 JRE runtime image
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

RUN groupadd --system libra && useradd --system --gid libra libra

COPY --from=backend-builder --chown=libra:libra /build/libra.jar /app/libra.jar

USER libra:libra

ENV PORT=8080 \
    SPRING_PROFILES_ACTIVE=prod \
    LIBRA_SEED_ENABLED=false \
    LIBRA_DEMO_PASSWORD_RESET=false

EXPOSE 8080

ENTRYPOINT ["java", "-Djdk.tls.namedGroups=x25519,secp256r1,secp384r1", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/libra.jar"]
