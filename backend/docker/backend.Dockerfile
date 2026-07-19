ARG BACKEND_BASE_IMAGE=m.daocloud.io/docker.io/library/eclipse-temurin:17-jre-jammy
FROM ${BACKEND_BASE_IMAGE}
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY target/Aifix-0.0.1-SNAPSHOT.jar app.jar
RUN mkdir -p /app/storage/uploads

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=8 \
    CMD curl -fsS http://localhost:8080/api/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
