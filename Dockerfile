FROM gradle:9.9.3-jdk17@sha256:aa1e3bfefad26736c02d5d359647a931558a7442077be97caa4b523b16d80adc AS build
USER gradle
WORKDIR /home/gradle/project
ENV GRADLE_USER_HOME=/home/gradle/cache
COPY --chown=gradle:gradle build.gradle.kts settings.gradle.kts VERSION ./
RUN gradle --no-daemon --no-watch-fs prepareDockerDependencies
COPY --chown=gradle:gradle src/main/ src/main/
RUN gradle --offline --no-daemon --no-watch-fs installDist

FROM build AS tests
COPY --chown=gradle:gradle src/test/ src/test/
RUN gradle --offline --no-daemon --no-watch-fs testClasses
ENTRYPOINT ["gradle", "--offline", "--no-daemon", "--no-watch-fs"]
CMD ["test", "jacocoTestReport"]

FROM eclipse-temurin:17-jre-jammy@sha256:fd8fcfc0a08450cb9989b780d5c2d4e62d10d94bb7a0624e41d5431dc09fbaf9 AS app
WORKDIR /app
COPY --from=build /home/gradle/project/build/install/connecthub/ /app/
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=6s --start-period=30s --retries=5 \
    CMD curl -fsS --max-time 5 "http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health" > /dev/null || exit 1
ENTRYPOINT ["java", "-cp", "/app/lib/*", "org.connecthub.ConnectHubApplication"]
