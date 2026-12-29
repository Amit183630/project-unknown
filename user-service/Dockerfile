# syntax=docker/dockerfile:1.7

FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace

COPY pom.xml .
COPY user-service/pom.xml user-service/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml

RUN --mount=type=cache,target=/root/.m2 \
    apk add --no-cache maven && \
    mvn -B -pl user-service dependency:go-offline

COPY user-service/src user-service/src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -pl user-service package -DskipTests

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=build /workspace/user-service/target/*.jar app.jar

# Enable Java 25 Compact Object Headers (JEP 519) for lower heap overhead
ENV JAVA_TOOL_OPTIONS="-XX:+UseCompactObjectHeaders -XX:MaxRAMPercentage=75.0"

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
