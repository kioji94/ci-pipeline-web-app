# Runtime-only image. The pipeline builds and tests the JAR first (mvn verify), then packages
# that exact, already-tested artifact: "build once, deploy the same thing everywhere".
FROM eclipse-temurin:21-jre-alpine

ARG GIT_COMMIT=unknown
ARG BUILD_NUMBER=local

LABEL org.opencontainers.image.title="ci-web-app" \
      org.opencontainers.image.revision="${GIT_COMMIT}" \
      org.opencontainers.image.version="${BUILD_NUMBER}"

RUN addgroup -S app && adduser -S app -G app
WORKDIR /app

# Spring Boot's repackage step leaves the original as *.jar.original, so this glob matches one file.
COPY target/ci-web-app-*.jar /app/app.jar

ENV GIT_COMMIT=${GIT_COMMIT} \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

USER app
EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=3s --start-period=25s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health/liveness | grep -q UP || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
