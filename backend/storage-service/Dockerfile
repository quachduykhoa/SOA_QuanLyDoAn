FROM docker.io/library/eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup && mkdir -p /app/uploads && chown -R appuser:appgroup /app
COPY --chown=appuser:appgroup target/*.jar app.jar
USER appuser
EXPOSE 8088
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
