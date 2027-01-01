# All services share this stage so Compose can reuse one Maven build.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup \
    && mkdir -p /app/uploads && chown -R appuser:appgroup /app
ARG SERVICE
ARG APP_PORT
COPY --from=build --chown=appuser:appgroup /src/${SERVICE}/target/*.jar app.jar
USER appuser
EXPOSE ${APP_PORT}
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
