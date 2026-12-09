FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
RUN groupadd --system --gid 10001 connecthub \
    && useradd --system --uid 10001 --gid 10001 --no-create-home connecthub
COPY --chown=10001:10001 build/install/connecthub/ /app/
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=6s --start-period=90s --retries=5 \
    CMD curl -fsS --max-time 5 "http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health" > /dev/null || exit 1
ENTRYPOINT ["java", "-cp", "/app/lib/*", "org.connecthub.ConnectHubApplication"]
