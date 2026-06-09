# syntax=docker/dockerfile:1
# Multi-stage build for the Ground Control Java Spring Boot API server.
# Build context = this directory (artifacts/api-server-java). Self-contained Maven module.

# ---------- Stage 1: build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Cache dependencies first (pom rarely changes vs src)
COPY pom.xml ./
RUN mvn -q -B dependency:go-offline

# Compile + package the Spring Boot fat jar
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Spring-repackaged executable jar (the *.jar.original is the plain one — ignore it)
COPY --from=build /build/target/api-server-java-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
