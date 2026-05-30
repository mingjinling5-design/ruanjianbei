FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY target/Aifix-0.0.1-SNAPSHOT.jar app.jar
RUN mkdir -p /app/storage/uploads

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
