FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd --system --gid 10001 connecthub \
    && useradd --system --uid 10001 --gid 10001 --no-create-home connecthub
COPY --chown=10001:10001 build/libs/connecthub.jar /app/connecthub.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/connecthub.jar"]
