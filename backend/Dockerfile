# ---- Build: Maven + Java 21 ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

# ---- Εκτέλεση: μόνο JRE ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home app && mkdir -p /app/logs && chown app /app/logs
COPY --from=build /app/target/*.jar app.jar
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
