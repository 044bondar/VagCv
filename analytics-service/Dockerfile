# Збірка: з кореня репозиторію виконати  mvn -pl analytics-service -am package -DskipTests
# Образ:  docker build -t vagcv/analytics-service ./analytics-service
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/analytics-service-*.jar app.jar
EXPOSE 8081 9091
ENTRYPOINT ["java", "-jar", "app.jar"]
