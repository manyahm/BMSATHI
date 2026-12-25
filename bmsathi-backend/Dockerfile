# Build from repository root so server/data/ is bundled for BMSATHI_AUTO_IMPORT:
#   docker build -f bmsathi-backend/Dockerfile .
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY bmsathi-backend/pom.xml ./pom.xml
RUN mvn -q -B dependency:go-offline
COPY bmsathi-backend/src ./src
RUN mvn -q -B clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/bmsathi-backend-1.0.0.jar ./app.jar
COPY server/data ./data
ENV BMSATHI_DATA_DIR=/app/data
ENV PORT=5000
EXPOSE 5000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
