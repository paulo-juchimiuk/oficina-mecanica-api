FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

FROM eclipse-temurin:25.0.4_7-jre-alpine
WORKDIR /app
RUN addgroup -S oficina && adduser -S oficina -G oficina
COPY --from=build /app/target/oficina-mecanica-api-*.jar app.jar
COPY --from=build /app/target/newrelic/newrelic.jar /opt/newrelic/newrelic.jar
ENV NEW_RELIC_AGENT_ENABLED=false
USER oficina
EXPOSE 8080
ENTRYPOINT ["java", "-javaagent:/opt/newrelic/newrelic.jar", "-jar", "app.jar"]
