# ---- build
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- run
FROM eclipse-temurin:17-jre
RUN useradd -r -u 1001 gp && mkdir -p /data/uploads /data/private && chown -R gp /data
WORKDIR /app
COPY --from=build /src/target/gram-panchayat-portal.jar app.jar
USER gp
ENV SPRING_PROFILES_ACTIVE=prod UPLOAD_DIR=/data/uploads PRIVATE_DIR=/data/private JAVA_OPTS="-Xms256m -Xmx512m"
VOLUME /data
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s CMD wget -qO- http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
