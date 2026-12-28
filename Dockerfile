# Stage 1: compile the React application
FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Stage 2: package it into the Spring Boot application (tests run in CI, not here)
FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
COPY backend/ ./
COPY --from=frontend /app/dist/ src/main/resources/static/
RUN sh ./mvnw -B -ntp package -DskipTests

# Stage 3: run as an unprivileged user
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --no-create-home speclint
COPY --from=backend /app/target/speclint-*.jar app.jar
USER speclint
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
