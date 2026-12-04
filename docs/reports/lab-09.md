> **Примітка:** звіт ЛР 9 зберігається тут; у корені репозиторію README описує останню виконану роботу.

# Лабораторна робота №9. Interservice communication

**Проєкт:** VAG.CV Fleet & Garage Platform
**Студент:** _ПІБ, група_ (заповніть)
**Гілка:** `lab-9-interservice`
**Звіти інших робіт:** [ЛР 1](lab-01.md), [ЛР 6](lab-06.md), [ЛР 7](lab-07.md)

---

## 1. Мета роботи

Навчити один сервіс (**A = `fleet-service`**) запитувати дані в іншого (**B = `analytics-service`**) через компактний, добре протестований клієнт так, щоб:

- решта коду не залежала від способу виклику (HTTP чи gRPC);
- повільна робота або відсутність сервісу B не призводили до зависання (явні тайм-аути та deadline);
- помилки віддаленого виклику перетворювалися на власні винятки і на коди 404 та 503.

## 2. Бізнес-дії, яким потрібні дані іншого сервісу

Дані, якими **володіє** `analytics-service`: ринкові ціни, реєстр історії авто за VIN, склад запчастин.

| № | Бізнес-дія в `fleet-service` | Порт (інтерфейс) | Ендпоінт `fleet-service` | Запит до `analytics-service` |
|---|---|---|---|---|
| 1 | Чи реалістична цільова ціна авто відносно ринку | `MarketPriceLookup` | `GET /api/vehicles/{id}/market-price` | REST `GET /api/analytics/market-price` / gRPC `GetMarketPrice` |
| 2 | Перевірка історії авто за VIN (ДТП, власники, скрутка пробігу) | `VinHistoryLookup` | `GET /api/vehicles/{id}/vin-history` | REST `GET /api/analytics/vin/{vin}` / gRPC `GetVinHistory` |
| 3 | Наявність запчастини на складі перед ремонтом | `PartsStockLookup` | `GET /api/parts/{partNumber}/stock` | REST `GET /api/analytics/parts/{partNumber}` / gRPC `GetPartStock` |

## 3. Архітектура

```mermaid
flowchart LR
    C[Postman / UI] --> CT[InsightRestController]
    CT --> SV[VehicleInsightService]
    CT --> P3((PartsStockLookup))
    SV --> P1((MarketPriceLookup))
    SV --> P2((VinHistoryLookup))
    P1 & P2 & P3 --> SEL{integration.analytics.client}
    SEL -->|http| H[HttpAnalyticsAdapter<br/>HTTP Interface + RestClient]
    SEL -->|grpc| G[GrpcAnalyticsAdapter<br/>blocking stub + deadline]
    H -->|REST :8081| B[analytics-service]
    G -->|gRPC :9091| B
    PROTO[[grpc-contracts<br/>analytics.proto]] -.генерує класи.-> G
    PROTO -.генерує класи.-> B
```

Модулі (`mvn verify` збирає все з кореня):

| Модуль | Роль |
|---|---|
| `grpc-contracts` | Один файл `analytics.proto`. Java-класи **генеруються під час збірки** (`protobuf-maven-plugin`), у репозиторії їх немає (лежать у `target/`, який в `.gitignore`) |
| `common` | Спільні DTO: `MarketPriceDto`, `VinHistoryDto`, `PartStockDto` (+ з ЛР 7) |
| `fleet-service` (A, порт 8080) | Порти, два адаптери, вибір адаптера, обробка помилок |
| `analytics-service` (B, порт 8081, gRPC 9091) | REST-ендпоінти й gRPC-сервер над одними й тими самими даними |

> Примітка щодо ЛР 7: сервіси й далі **не залежать один від одного**; спільними є лише два модулі без бізнес-логіки: `common` (DTO) і `grpc-contracts` (контракт gRPC, якого вимагає ця лабораторна).

## 4. Відповідність вимогам лабораторної

| № | Вимога | Реалізація |
|---|---|---|
| 1 | Декларативний HTTP-клієнт у сервісі A | `fleet-service/.../integration/http/AnalyticsHttpApi`: Spring **HTTP Interface** (`@HttpExchange`/`@GetExchange`), реалізацію генерує `HttpServiceProxyFactory` поверх `RestClient` |
| 2 | 2-3 власні інтерфейси («порти») | `MarketPriceLookup`, `VinHistoryLookup`, `PartsStockLookup`; їх використовують `VehicleInsightService` і `InsightRestController` |
| 3 | Один `.proto` у модулі контрактів, класи генеруються при збірці | `grpc-contracts/src/main/proto/analytics.proto`; від модуля залежать обидва сервіси |
| 4 | gRPC-сервер у B: запускається/зупиняється з застосунком, за замовчуванням вимкнений, порт з налаштувань, `NOT_FOUND` | `GrpcServerLifecycle` (`SmartLifecycle`), `@ConditionalOnProperty analytics.grpc.enabled=true` (за замовчуванням `false`), `analytics.grpc.port`; відсутній елемент дає `Status.NOT_FOUND` у `AnalyticsGrpcService` |
| 5 | gRPC-клієнт у A як другий адаптер того самого інтерфейсу; канал з конфігурації; deadline на кожен виклик | `GrpcAnalyticsAdapter` реалізує ті самі порти; `stub.withDeadlineAfter(...)` на кожен виклик |
| 6 | Вибір адаптера властивістю; невідоме значення зупиняє старт | `integration.analytics.client` = `http` або `grpc`; `AdapterType.parse` кидає виняток, застосунок не стартує |
| 7 | REST- і gRPC-адреси як властивості зі значеннями за замовчуванням, перевизначення змінними оточення | див. таблицю в розділі 5 |
| 8 | Явні тайм-аути: HTTP connect/read, gRPC deadline, з конфігурації | див. розділ 5; нульові або від'ємні значення відхиляються при старті |
| 9 | Уніфікована обробка помилок, власні винятки, 404 і 503, решта коду не бачить `RestClientException`/`StatusRuntimeException` | див. розділ 6 |

## 5. Конфігурація

`fleet-service/src/main/resources/application.yml`:

| Властивість | Змінна оточення | За замовчуванням | Призначення |
|---|---|---|---|
| `integration.analytics.client` | `ANALYTICS_CLIENT` | `http` | Вибір адаптера: `http` або `grpc` |
| `integration.analytics.http.base-url` | `ANALYTICS_HTTP_URL` | `http://localhost:8081` | REST-адреса сервісу B |
| `integration.analytics.http.connect-timeout` | `ANALYTICS_HTTP_CONNECT_TIMEOUT` | `2s` | Тайм-аут встановлення з'єднання |
| `integration.analytics.http.read-timeout` | `ANALYTICS_HTTP_READ_TIMEOUT` | `3s` | Тайм-аут читання відповіді |
| `integration.analytics.grpc.target` | `ANALYTICS_GRPC_TARGET` | `localhost:9091` | gRPC-адреса сервісу B |
| `integration.analytics.grpc.deadline` | `ANALYTICS_GRPC_DEADLINE` | `3s` | Deadline кожного gRPC-виклику |

`analytics-service/src/main/resources/application.yml`:

| Властивість | Змінна оточення | За замовчуванням | Призначення |
|---|---|---|---|
| `analytics.grpc.enabled` | `ANALYTICS_GRPC_ENABLED` | `false` | Увімкнення gRPC-сервера |
| `analytics.grpc.port` | `ANALYTICS_GRPC_PORT` | `9091` | Порт gRPC-сервера |

У Docker адреси перевизначаються змінними, наприклад `ANALYTICS_HTTP_URL=http://analytics-service:8081`, `ANALYTICS_GRPC_TARGET=analytics-service:9091`. У `docker-compose.yml` профіль `apps` запускає `analytics-service` з `ANALYTICS_GRPC_ENABLED=true`.

## 6. Уніфікована обробка помилок

Обидва адаптери перетворюють помилки транспорту на **два власні винятки**:

| Ситуація | HTTP-адаптер | gRPC-адаптер | Власний виняток | Відповідь `fleet-service` |
|---|---|---|---|---|
| Елемента немає | `404` | `NOT_FOUND` | `RemoteNotFoundException` | **404** |
| Відмова з'єднання | `ResourceAccessException` | `UNAVAILABLE` | `RemoteUnavailableException` | **503** |
| Тайм-аут / deadline | read timeout | `DEADLINE_EXCEEDED` | `RemoteUnavailableException` | **503** |
| Помилка сервера | `5xx` | `INTERNAL`, `UNKNOWN`... | `RemoteUnavailableException` | **503** |
| Будь-який інший статус | інші `4xx` | будь-який статус, окрім `NOT_FOUND` | `RemoteUnavailableException` | **503** |

`ApiExceptionHandler` (`@RestControllerAdvice`) перетворює `RemoteNotFoundException` на 404, а `RemoteUnavailableException` на 503 (`ProblemDetail`). Типи транспорту (`RestClientException`, `StatusRuntimeException`) існують лише в пакеті `integration.*`; це перевіряє окремий тест `NoTransportTypesLeakTest`.

## 7. Тести

| Клас | Що перевіряє |
|---|---|
| `HttpAnalyticsAdapterTest` | Справжній HTTP-сервер: 200, 404, 500, 400, **read timeout** (не чекає повільну відповідь), відмова з'єднання, відхилення нульових тайм-аутів |
| `GrpcAnalyticsAdapterTest` | Справжній gRPC-сервер: успіх, `NOT_FOUND`, `INTERNAL`, **deadline**, сервер вимкнений, нульовий deadline |
| `AnalyticsClientConfigTest` | Вибір адаптера за властивістю, **невідоме значення зупиняє старт**, нульовий тайм-аут зупиняє старт |
| `VehicleInsightServiceTest` | Бізнес-логіка з простими моками портів (без HTTP і gRPC) |
| `ApiExceptionHandlerRemoteTest` | Власні винятки дають 404 і 503 |
| `NoTransportTypesLeakTest` | Решта коду не імпортує типи транспорту |
| `AnalyticsGrpcServiceTest` (B) | gRPC-сервер: дані, `NOT_FOUND`, `INVALID_ARGUMENT` |
| `GrpcServerLifecycleTest` (B) | За замовчуванням сервера немає; з властивістю стартує й зупиняється разом з контекстом |
| `AnalyticsLookupControllerTest`, `MarketCatalogTest` (B) | REST-ендпоінти (200/404/400) і каталог цін |

## 8. Запуск і перевірка

```
docker compose up -d                  # PostgreSQL + Keycloak
```

Запустіть `AnalyticsApplication` (8081) і `GarageApplication` (8080). Postman-колекція: `postman/vagcv-garage-lab9.postman_collection.json` (токени з папки 0, потім папка 9).

**Режим HTTP (за замовчуванням):** змінних задавати не треба. У логу `fleet-service`: `Analytics adapter: HTTP -> http://localhost:8081 ...`.

**Режим gRPC:**
- `analytics-service`: змінна `ANALYTICS_GRPC_ENABLED=true`, у логу `gRPC server started on port 9091`;
- `fleet-service`: змінна `ANALYTICS_CLIENT=grpc`, у логу `Analytics adapter: gRPC -> localhost:9091 ...`.

Ті самі запити Postman повертають ті самі відповіді в обох режимах: код, що викликає порти, про спосіб виклику нічого не знає.

**Перевірка помилок:** неіснуюча запчастина `GET /api/parts/NO-SUCH-PART/stock` дає `404`; після зупинки `analytics-service` будь-який запит дає `503`; `ANALYTICS_CLIENT=soap` не дає застосунку стартувати.

## 9. Скріншоти

Файли в `../screenshots/lab-09/`.

**01. Збірка з контрактом**
![01](../screenshots/lab-09/01-mvn-verify-success.png)
`mvn verify` з кореня: `protobuf:compile` / `compile-custom` у `grpc-contracts`, усі модулі `SUCCESS`.

**02. Згенеровані класи не в репозиторії**
![02](../screenshots/lab-09/02-generated-sources.png)
`analytics.proto` та згенеровані класи в `grpc-contracts/target/generated-sources/protobuf` (папка `target` не комітиться).

**03. Режим HTTP**
![03](../screenshots/lab-09/03-http-mode.png)
Запит `GET /api/vehicles/1/market-price` у Postman і рядок логу `Analytics adapter: HTTP`.

**04. Режим gRPC**
![04](../screenshots/lab-09/04-grpc-mode.png)
Той самий запит, та сама відповідь; у логах `Analytics adapter: gRPC` і `gRPC server started on port 9091`.

**05. 404 для неіснуючого елемента**
![05](../screenshots/lab-09/05-remote-not-found-404.png)
`GET /api/parts/NO-SUCH-PART/stock` повертає `404`.

**06. 503 коли сервіс B недоступний**
![06](../screenshots/lab-09/06-service-unavailable-503.png)
Після зупинки `analytics-service` запит повертає `503` швидко (в межах тайм-ауту), без зависання.

**07. Невідоме значення властивості**
![07](../screenshots/lab-09/07-unknown-adapter-fails-startup.png)
Запуск з `ANALYTICS_CLIENT=soap`: застосунок не стартує, у логу `allowed values: http, grpc`.

## 10. Висновки

`fleet-service` отримує дані від `analytics-service` через три порти, а спосіб виклику (декларативний HTTP-клієнт або gRPC) визначається однією властивістю. Тайм-аути та deadline задаються конфігурацією, помилки обох транспортів зведені до двох власних винятків і до кодів 404 та 503, а gRPC-контракт описано одним `.proto`, з якого класи генеруються при збірці.
