# Збірка: з кореня репозиторію виконати  mvn -pl fleet-service -am package -DskipTests
# Образ:  docker build -t vagcv/fleet-service ./fleet-service
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/fleet-service-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
