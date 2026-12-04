> **Примітка:** після ЛР 9 до проєкту додано модуль `grpc-contracts` і версію `0.3.0`; цей звіт описує стан на момент ЛР 7.

# Лабораторна робота №7. Multi-module Maven

**Проєкт:** VAG.CV Fleet & Garage Platform
**Студент:** _ПІБ, група_ (заповніть)
**Гілка:** `lab-7-multimodule`
**Звіти попередніх робіт:** [ЛР 1](docs/reports/lab-01.md), [ЛР 6](docs/reports/lab-06.md)

> У завданні цю роботу названо «Лабораторна №6, Multi-module maven» (файл `Lab_7_Microservices_intro`). У нумерації курсу це лабораторна №7.

---

## 1. Мета роботи

Розділити монолітний застосунок на кілька незалежних сервісів в одному репозиторії з **одним процесом збірки**: кожен сервіс має власний `main`, порт, тести та Dockerfile і запускається, тестується й розгортається окремо. Батьківський POM лише об'єднує модулі й містить спільні елементи.

## 2. Структура репозиторію

```
vagcv-garage/                      <- корінь репозиторію
├── pom.xml                        <- батьківський POM (packaging = pom)
├── common/                        <- спільні DTO (бібліотека, без main)
│   └── src/main/java/com/vagcv/common/dto/
├── fleet-service/                 <- облік автопарку, безпека, Quartz (ЛР 1 і 6), порт 8080
│   ├── Dockerfile
│   └── src/main/{java,resources/application.yml}, src/test
├── analytics-service/             <- розрахунок маржинальності угоди, порт 8081
│   ├── Dockerfile
│   └── src/main/{java,resources/application.yml}, src/test
├── notification-service/          <- прийом сповіщень, порт 8082
│   ├── Dockerfile
│   └── src/main/{java,resources/application.yml}, src/test
├── docker-compose.yml             <- інфраструктура (PostgreSQL, Keycloak)
├── keycloak/, postman/, docs/
```

| Модуль | Тип | Порт | Головний клас | Призначення |
|---|---|---|---|---|
| `common` | jar-бібліотека | н/д | немає | `MarginRequest`, `MarginResponse`, `NotificationMessage` (лише DTO) |
| `fleet-service` | Spring Boot | **8080** | `GarageApplication` | Автопарк, Keycloak/JWT, Liquibase, Quartz (весь код ЛР 1 і ЛР 6) |
| `analytics-service` | Spring Boot | **8081** | `AnalyticsApplication` | `POST /api/analytics/margin`: собівартість, прибуток, ROI |
| `notification-service` | Spring Boot | **8082** | `NotificationApplication` | `POST/GET /api/notifications` |

Чому такий поділ: за предметною областю автогаража це окремі відповідальності (облік автопарку, аналітика угод, сповіщення). Далі (ЛР 8–10) між ними з'являться брокер повідомлень, міжсервісні виклики і відмовостійкість.

## 3. Відповідність сценаріям завдання

### Сценарій 1: кореневий POM
- `pom.xml` має `<packaging>pom</packaging>`.
- У `<modules>` перелічено всі чотири модулі: `common`, `fleet-service`, `analytics-service`, `notification-service`.
- Кожен модуль має `<parent>` з `artifactId = vagcv-platform`, `relativePath = ../pom.xml`.
- `mvn verify` з кореня збирає й тестує всі модулі (скріншот 03).

### Сценарій 2: спільна залежність лише в батьківському POM
`spring-boot-starter-test` потрібен усім модулям, тому оголошений **тільки** в `<dependencies>` кореневого POM (scope `test`). У POM жодного модуля його немає. У кореневому `<dependencyManagement>` додатково зафіксована версія модуля `common`, тому сервіси підключають його без вказання версії.

### Сценарій 3: власний main, `application.yml`, порт, плагін
| Сервіс | Main | `application.yml` | Порт |
|---|---|---|---|
| fleet-service | `GarageApplication` | `fleet-service/src/main/resources/application.yml` | 8080 |
| analytics-service | `AnalyticsApplication` | `analytics-service/src/main/resources/application.yml` | 8081 |
| notification-service | `NotificationApplication` | `notification-service/src/main/resources/application.yml` | 8082 |

`spring-boot-maven-plugin` оголошений у `<build>` власного POM кожного сервісу. У батьківському POM і в `common` його немає (`common` це звичайна бібліотека, її не треба пакувати як виконуваний jar).

### Сценарій 4: сервіси не залежать один від одного
- `fleet-service` не залежить ні від кого з модулів проєкту.
- `analytics-service` і `notification-service` залежать **лише** від `common`.
- `common` містить виключно `record`-DTO без Spring і без бізнес-логіки.
- Підтвердження: `mvn compile dependency:tree -Dincludes=com.vagcv` (скріншот 04).

## 4. Тести

У кожного сервісу власні тести (запускаються з кореня через `mvn verify`):

| Модуль | Тести |
|---|---|
| `fleet-service` | Тести з ЛР 1 і ЛР 6 (`@PreAuthorize`, конфігурація Quartz, job-и, сервіси) |
| `analytics-service` | `MarginCalculatorTest` (розрахунок, збиткова угода, відсутнє поле), `AnalyticsControllerTest` (`@WebMvcTest`: 200 і 400) |
| `notification-service` | `NotificationStoreTest`, `NotificationControllerTest` (`@WebMvcTest`: 202/200 і 400) |

## 5. Dockerfile

Кожен сервіс має власний `Dockerfile` у своїй папці (образ на `eclipse-temurin:21-jre`, копіює зібраний jar, `EXPOSE` власного порту).

```
mvn -pl analytics-service -am package -DskipTests
docker build -t vagcv/analytics-service ./analytics-service
docker run -p 8081:8081 vagcv/analytics-service
```

`-pl analytics-service -am` збирає один сервіс разом з модулями, від яких він залежить (`common`), тобто сервіси справді збираються й розгортаються окремо.

## 6. Запуск

```
docker compose up -d           # PostgreSQL + Keycloak (потрібні лише fleet-service)
```

Запустіть три застосунки (`GarageApplication`, `AnalyticsApplication`, `NotificationApplication`) або з IDE, або:

```
mvn -pl analytics-service spring-boot:run
mvn -pl notification-service spring-boot:run
```

Приклади запитів до сервісів, що не потребують БД:

```
POST http://localhost:8081/api/analytics/margin
{"purchasePrice":5200,"repairCost":600,"targetResalePrice":6900}
-> {"totalCost":5800,"profit":1100,"roiPercent":18.97}

POST http://localhost:8082/api/notifications
{"recipient":"mechanic_user","subject":"Car ready","body":"Golf is ready for sale"}
-> 202 Accepted
GET  http://localhost:8082/api/notifications
```

## 7. Скріншоти

Файли в `../screenshots/lab-07/`.

**01. Структура проєкту**
![01](../screenshots/lab-07/01-project-structure.png)
Дерево проєкту: чотири модулі, у кожного сервісу `Dockerfile`, `application.yml` і `src/test`.

**02. Кореневий POM**
![02](../screenshots/lab-07/02-root-pom.png)
`packaging = pom`, секція `<modules>`, спільна залежність `spring-boot-starter-test`.

**03. `mvn verify` з кореня**
![03](../screenshots/lab-07/03-mvn-verify-success.png)
`Reactor Summary`: усі п'ять проєктів (корінь і чотири модулі) `SUCCESS`, `BUILD SUCCESS`.

**04. Залежності між модулями**
![04](../screenshots/lab-07/04-dependency-tree.png)
`mvn compile dependency:tree -Dincludes=com.vagcv`: сервіси залежать лише від `common`.

**05. Сервіси працюють на різних портах**
![05](../screenshots/lab-07/05-services-respond.png)
Відповіді `analytics-service` (8081) і `notification-service` (8082).

## 8. Висновки

Монолітний проєкт розділено на `fleet-service`, `analytics-service` і `notification-service` зі спільною бібліотекою DTO `common`. Збірка, тести та перевірка залежностей виконуються однією командою з кореня, а кожен сервіс при цьому незалежний за кодом, портом, конфігурацією, тестами та образом.
