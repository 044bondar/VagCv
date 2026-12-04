# Збірка: з кореня репозиторію виконати  mvn -pl notification-service -am package -DskipTests
# Образ:  docker build -t vagcv/notification-service ./notification-service
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/notification-service-*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
