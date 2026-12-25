# Multi-stage full-stack build from repository root:
#   docker build -f bmsathi-backend/Dockerfile .
# Stage 1: Build React + Vite frontend
FROM node:22-alpine AS frontend
WORKDIR /client
COPY client/package.json client/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY client ./
ENV VITE_API_URL=
RUN npm run build

# Stage 2: Build Spring Boot backend with bundled frontend static assets
FROM maven:3.9.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY bmsathi-backend/pom.xml ./pom.xml
RUN mvn -q -B dependency:go-offline
COPY bmsathi-backend/src ./src
COPY --from=frontend /client/dist ./src/main/resources/static
RUN mvn -q -B clean package -DskipTests

# Stage 3: Minimal Java 21 runtime + bundled server/data/ for BMSATHI_AUTO_IMPORT
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /app/target/bmsathi-backend-1.0.0.jar ./app.jar
COPY server/data ./data
ENV BMSATHI_DATA_DIR=/app/data
ENV PORT=5000
EXPOSE 5000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
