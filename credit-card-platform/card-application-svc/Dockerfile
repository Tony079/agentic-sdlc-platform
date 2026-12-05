FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/card-application-svc-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8081
RUN useradd --system --uid 1001 appuser
USER appuser
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
