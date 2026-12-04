# Лабораторна робота №10. Resilience

**Проєкт:** VAG.CV Fleet & Garage Platform
**Студент:** _ПІБ, група_ (заповніть)
**Гілка:** `lab-10-resilience`
**Звіти інших робіт:** [ЛР 1](docs/reports/lab-01.md), [ЛР 6](docs/reports/lab-06.md), [ЛР 7](docs/reports/lab-07.md), [ЛР 9](docs/reports/lab-09.md)

---

## 1. Мета роботи

Зробити так, щоб збій однієї частини системи не перетворювався на дубльовані дані, купу потоків очікування або повний збій:

1. виклик служби A (`fleet-service`) до служби B (`analytics-service`) переживає ненадійну або відсутню B (**Resilience4j**: Retry, Circuit Breaker, Fallback);
2. клієнт, який повторює запит після втраченої відповіді, не створює дублікатів (**ключ ідемпотентності** `Idempotency-Key`);
3. заплановане завдання виконується один раз, навіть коли сервіс запущено у двох екземплярах (**ShedLock** з блокуванням у БД).

## 2. Що саме захищається

Три бізнес-дії з ЛР 9 (порти `MarketPriceLookup`, `VinHistoryLookup`, `PartsStockLookup`):

| № | Бізнес-дія | Порт | Ендпоінт `fleet-service` |
|---|---|---|---|
| 1 | Чи реалістична цільова ціна авто відносно ринку | `MarketPriceLookup` | `GET /api/vehicles/{id}/market-price` |
| 2 | Перевірка історії авто за VIN | `VinHistoryLookup` | `GET /api/vehicles/{id}/vin-history` |
| 3 | Наявність запчастини на складі | `PartsStockLookup` | `GET /api/parts/{partNumber}/stock` |

Для частини 2 обрано POST-ендпоінт, що **створює об'єкт**: `POST /api/vehicles` (додавання авто в автопарк).
Для частини 3 запланований метод: прибирання прострочених ключів ідемпотентності (`IdempotencyPurgeJob`).

## 3. Архітектура

```mermaid
flowchart LR
    C[InsightRestController<br/>VehicleInsightService] --> P((порти<br/>MarketPriceLookup<br/>VinHistoryLookup<br/>PartsStockLookup))
    P --> D["ResilientAnalyticsPorts<br/>(@Primary декоратор)<br/>@Retry + @CircuitBreaker + fallback"]
    D --> R[raw adapter<br/>HTTP або gRPC з ЛР 9]
    R --> B[analytics-service]
```

Декоратор `ResilientAnalyticsPorts` **реалізує той самий інтерфейс** `AnalyticsPorts`, **огортає** справжній адаптер із ЛР 9 і містить анотації Resilience4j. Справжній адаптер зареєстрований під ім'ям `rawAnalyticsPorts`, декоратор позначений `@Primary`, тому контролери й сервіси отримують декоратор, **не змінившись жодним рядком** і не знаючи про Resilience4j (це перевіряє тест `NoResilienceTypesLeakTest`).

Порядок аспектів: **Retry( CircuitBreaker( виклик ) )**. Кожна спроба проходить через вимикач і потрапляє в його статистику. Коли вимикач розмикається, наступна спроба відхиляється, fallback перетворює це на `CircuitOpenException`, а Retry його не повторює.

## 4. Відповідність вимогам лабораторної

| № | Вимога | Реалізація |
|---|---|---|
| 1a | Декоратор порту: реалізує інтерфейс, огортає клієнт, анотації Resilience4j; контролери й сервіси не змінюються | `integration/resilience/ResilientAnalyticsPorts` (`implements AnalyticsPorts`, делегує в `rawAnalyticsPorts`); `@Primary`; `NoResilienceTypesLeakTest` |
| 1b | Retry лише для помилок, що можуть бути тимчасовими | `retry-exceptions: RemoteUnavailableException` (з'єднання, тайм-аут, 5xx). `RemoteNotFoundException` і `CircuitOpenException` у `ignore-exceptions` |
| 1c | Circuit Breaker: розмикається після збоїв, відхиляє виклики, через час пропускає кілька пробних, «не знайдено» не є збоєм | `@CircuitBreaker(name="analytics")`; `record-exceptions: RemoteUnavailableException`, `ignore-exceptions: RemoteNotFoundException`; перехід OPEN → HALF_OPEN автоматичний |
| 1d | Fallback: «відхилено» -> власний виняток; обробник дає 503 з поясненням; виняток відмінний від звичайних | `fallbackMethod` спрацьовує **лише** на `CallNotPermittedException` і кидає `CircuitOpenException` (не нащадок `RemoteUnavailableException`); `ApiExceptionHandler.circuitOpen` -> 503 `ProblemDetail` |
| 1e | Усі числа в YAML | розділ 5; перевіряє `ResilienceConfigTest` |
| 1f | Логи: кожна повторна спроба й кожна зміна стану вимикача | `ResilienceLoggingConfig` (`RegistryEventConsumer`): рядки `RETRY ...` і `CIRCUIT BREAKER ... state X -> Y` |
| 2a | POST-ендпоінт, що створює об'єкт, приймає `Idempotency-Key` | `POST /api/vehicles`, заголовок необов'язковий |
| 2b | Перший запит обробляється і зберігається; повтор отримує ту саму відповідь без повторного створення | `IdempotencyService` + таблиця `idempotency_keys`; відповідь-повтор має заголовок `Idempotent-Replayed: true` |
| 2c | Ключ прив'язаний до користувача; 5xx не зберігаються; без заголовка звичайний режим | унікальна пара `(username, idem_key)`; помилка дії знімає захоплення, відповідь не зберігається; `key == null` -> звичайне виконання |
| 3a | Один `@Scheduled` метод | `IdempotencyPurgeJob.purgeExpiredKeys` (єдиний у проєкті; перевіряє `IdempotencyPurgeJobTest`) |
| 3b | Захист ShedLock, замки в БД | `@SchedulerLock`, `JdbcTemplateLockProvider` (`usingDbTime`), таблиця `shedlock` (Liquibase `005`) |
| 3c | Два екземпляри, метод працює лише на одному | розділ 8 і скріншоти 06-07 |

## 5. Конфігурація (`fleet-service/src/main/resources/application.yml`)

**Retry** (`resilience4j.retry.instances.analytics`):

| Властивість | Значення | Призначення |
|---|---|---|
| `max-attempts` | 3 | усього спроб (перша + 2 повтори) |
| `wait-duration` | 300ms | пауза перед повтором |
| `enable-exponential-backoff` / `exponential-backoff-multiplier` | true / 2 | паузи 300 мс -> 600 мс |
| `retry-exceptions` | `RemoteUnavailableException` | що повторюємо |
| `ignore-exceptions` | `RemoteNotFoundException`, `CircuitOpenException` | що не повторюємо |

**Circuit Breaker** (`resilience4j.circuitbreaker.instances.analytics`):

| Властивість | Значення | Призначення |
|---|---|---|
| `sliding-window-type` | COUNT_BASED | вікно за кількістю викликів |
| `sliding-window-size` | 6 | розмір вікна |
| `minimum-number-of-calls` | 4 | мінімум викликів для рішення |
| `failure-rate-threshold` | 50 | поріг збоїв (%) для розмикання |
| `wait-duration-in-open-state` | 20s | тривалість очікування в розімкненому стані |
| `permitted-number-of-calls-in-half-open-state` | 2 | кількість пробних запитів |
| `automatic-transition-from-open-to-half-open-enabled` | true | перехід у HALF_OPEN без нового виклику |
| `record-exceptions` / `ignore-exceptions` | `RemoteUnavailableException` / `RemoteNotFoundException` | що збій, а що ні |

**Ідемпотентність і планувальник** (`idempotency.*`): `ttl: 24h`, `purge.cron: "*/20 * * * * *"` (для демо кожні 20 с), `purge.lock-at-most-for: PT30S`, `purge.lock-at-least-for: PT15S`.

## 6. Частина 1: Retry, Circuit Breaker, Fallback

**Що відбувається, коли `analytics-service` вимкнено** (вікно 6, мінімум 4 виклики, поріг 50%):

| Запит до `fleet-service` | Що робить декоратор | Відповідь |
|---|---|---|
| 1-й | 3 спроби (300 мс, 600 мс паузи), усі невдалі = 3 збої у вікні; мінімуму 4 ще немає | `503` "analytics-service ... unavailable" |
| 2-й | 4-а невдала спроба -> збоїв 100% >= 50% -> **CLOSED -> OPEN**; наступна спроба відхилена, fallback кидає `CircuitOpenException` | `503` "circuit breaker 'analytics' is OPEN ... rejected without calling the service" |
| наступні (20 с) | миттєво відхиляються, до сервісу B **не доходять** | `503` (circuit OPEN) |
| через 20 с | **OPEN -> HALF_OPEN**, пропускаються 2 пробні запити | залежить від B |
| B працює, 2 пробні успішні | **HALF_OPEN -> CLOSED** | `200` |

Запит `GET /api/parts/NO-SUCH-PART/stock` (404 від B) не повторюється й не рахується як збій: вимикач залишається замкненим скільки б таких запитів не було.

Приклад логу (`fleet-service`):

```
WARN  com.vagcv.garage.resilience : RETRY 'analytics': attempt #1 failed (RemoteUnavailableException: ...), next attempt in 300 ms
WARN  com.vagcv.garage.resilience : RETRY 'analytics': attempt #2 failed (RemoteUnavailableException: ...), next attempt in 600 ms
ERROR com.vagcv.garage.resilience : RETRY 'analytics': giving up after 3 attempts (RemoteUnavailableException: ...)
WARN  com.vagcv.garage.resilience : CIRCUIT BREAKER 'analytics': state CLOSED -> OPEN
WARN  com.vagcv.garage.resilience : CIRCUIT BREAKER 'analytics': call rejected (OPEN), analytics-service was NOT called
WARN  com.vagcv.garage.resilience : CIRCUIT BREAKER 'analytics': state OPEN -> HALF_OPEN
WARN  com.vagcv.garage.resilience : CIRCUIT BREAKER 'analytics': state HALF_OPEN -> CLOSED
```

## 7. Частина 2: ключ ідемпотентності

`POST /api/vehicles` з заголовком `Idempotency-Key: <довільний рядок до 255 символів>`.

Алгоритм (`IdempotencyService`):

1. **Заголовка немає** -> звичайне виконання, нічого не зберігається.
2. **Захоплення ключа**: `INSERT ... ON CONFLICT (username, idem_key) DO NOTHING`. Атомарність забезпечує унікальне обмеження БД, тому з двох одночасних запитів з однаковим ключем дію виконає лише один.
3. Захопив -> виконує дію -> зберігає статус і тіло відповіді (`COMPLETED`).
4. Не захопив (запис існує): інше тіло запиту (SHA-256 від JSON) -> **422**; ще виконується -> **409**; завершено -> повертається **збережена** відповідь, дія **не** виконується повторно, додається заголовок `Idempotent-Replayed: true`.
5. Дія кинула виняток -> захоплення знімається, **відповідь не зберігається**, клієнт може повторити з тим самим ключем.

| Ситуація | Результат |
|---|---|
| Перший запит з ключем | `201`, авто створено, відповідь збережена |
| Повтор: той самий користувач, ключ і тіло | `201` ті самі `id` та дані, `Idempotent-Replayed: true`, **нового авто немає** |
| Той самий ключ, інший користувач | окремий запит (ключ прив'язаний до користувача) |
| Той самий ключ, інше тіло | `422` |
| Запит із цим ключем ще виконується | `409` |
| Помилка сервера (5xx) або будь-який виняток | не зберігається, повтор виконується заново |
| Заголовка немає | звичайна поведінка |

**Рішення щодо 4xx.** Збереження стосується лише успішних відповідей. Помилки клієнта (наприклад, 409 «VIN вже існує») нічого не створюють, тому зберігати їх немає сенсу: після виправлення запиту клієнт може повторити його з тим самим ключем.

**Відомі обмеження.** Якщо застосунок впаде між створенням авто та збереженням відповіді, запис лишиться `IN_PROGRESS` до видалення за `ttl` (повтор дає 409). Для навчального проєкту це свідомий компроміс; запланований purge прибирає такі записи.

## 8. Частина 3: ShedLock

```java
@Scheduled(cron = "${idempotency.purge.cron}")
@SchedulerLock(name = "purgeExpiredIdempotencyKeys",
        lockAtMostFor = "${idempotency.purge.lock-at-most-for}",
        lockAtLeastFor = "${idempotency.purge.lock-at-least-for}")
public void purgeExpiredKeys() { ... }
```

- `LockProvider` = `JdbcTemplateLockProvider` з `usingDbTime()`: час замка береться з годинника БД, а не з комп'ютерів екземплярів.
- Таблиця `shedlock(name PK, lock_until, locked_at, locked_by)` створюється Liquibase (`005-lab10-tables.yaml`).
- `lockAtMostFor`: страховка, якщо екземпляр із замком упаде. `lockAtLeastFor`: замок тримається не менше цього часу, навіть коли метод завершився миттєво.
- На екземплярі, який замок не отримав, у логу (рівень DEBUG для `net.javacrumbs.shedlock`) видно `Not executing 'purgeExpiredIdempotencyKeys'. It's locked.`

## 9. Тести

| Клас | Що перевіряє |
|---|---|
| `ResilientAnalyticsPortsTest` | У справжньому Spring-контексті з AOP: повтор тимчасової помилки; відмова після 3 спроб; «не знайдено» не повторюється й не є збоєм; розімкнений вимикач **не доходить** до сервісу B; HALF_OPEN -> CLOSED після пробних запитів |
| `ResilienceConfigTest` | Параметри Retry і Circuit Breaker справді лежать у `application.yml` |
| `NoResilienceTypesLeakTest` | Типи Resilience4j імпортуються лише в `integration.resilience` |
| `IdempotencyServiceTest` | Без ключа; повтор = та сама відповідь і одне створення; різні користувачі = різні запити; інше тіло = 422; помилка не зберігається, повтор можливий; паралельний запит = 409; некоректний ключ = 400; purge видаляє лише прострочені |
| `IdempotencyPurgeJobTest` | Єдиний `@Scheduled` метод має `@SchedulerLock`, параметри беруться з конфігурації |
| `ApiExceptionHandlerRemoteTest` | `CircuitOpenException` -> 503 з поясненням і не є `RemoteUnavailableException`; статуси ідемпотентності |
| тести ЛР 1-9 | без змін, усі зелені |

## 10. Запуск і перевірка

```
docker compose up -d                  # PostgreSQL + Keycloak
```

Запустіть `AnalyticsApplication` (8081) і `GarageApplication` (8080). Postman-колекція: `postman/vagcv-garage-lab10.postman_collection.json` (токени з папки 0, далі 10a та 10b).

**Resilience:** зупиніть `AnalyticsApplication`, 3-4 рази виконайте `GET /api/parts/BRK-001/stock`, дивіться лог. Запустіть `AnalyticsApplication` знову, зачекайте 20 с і повторіть запит.

**Ідемпотентність:** папка 10b у Postman, запити 1-6 по порядку.

**ShedLock:** другий екземпляр `fleet-service` (VM options: `-Dserver.port=8083 -Dspring.quartz.auto-startup=false`). Quartz з ЛР 6 не налаштований як кластер, тому на другому екземплярі його вимкнено; це не стосується ShedLock.

## 11. Підтвердження роботи

Скріншот збірки та автоматичних тестів: `docs/screenshots/lab-10/01-mvn-verify-success.png`.

![01](docs/screenshots/lab-10/01-mvn-verify-success.png)
`mvn verify` з кореня: усі 6 модулів `SUCCESS`, у тому числі тести `fleet-service`.

Поведінку кожної частини перевіряють автоматичні тести (розділ 9), які виконуються у складі `mvn verify`:

| Вимога | Тест, що це підтверджує |
|---|---|
| Retry лише для тимчасових помилок | `ResilientAnalyticsPortsTest`: `transientFailureIsRetriedAndThenSucceeds`, `givesUpAfterMaxAttempts`, `notFoundIsNeverRetried` |
| Circuit Breaker розмикається й відхиляє виклики без звернення до B | `openCircuitRejectsCallsWithoutReachingServiceB` |
| «Не знайдено» не вважається збоєм | `notFoundIsNotCountedAsFailure` |
| Пробні запити й повернення в CLOSED | `circuitClosesAgainAfterTrialCallsSucceed` |
| Fallback -> власний виняток -> 503 | `ApiExceptionHandlerRemoteTest.circuitOpenIsNotARemoteUnavailableException`, `circuitOpenIs503WithExplanation` |
| Числа лежать у YAML | `ResilienceConfigTest` |
| Ключ ідемпотентності (повтор, користувач, 5xx, без заголовка) | `IdempotencyServiceTest` |
| Один `@Scheduled` метод під `@SchedulerLock` | `IdempotencyPurgeJobTest` |

Ручну перевірку можна повторити за розділом 10 за допомогою Postman-колекції `postman/vagcv-garage-lab10.postman_collection.json`. Очікуваний вигляд логу під час відмови сервісу B наведено в розділі 6.

## 12. Висновки

Виклик до `analytics-service` захищений декоратором із повтором лише тимчасових помилок, автоматичним вимикачем і власним винятком для відхилених викликів (503 з поясненням); усі параметри лежать у YAML, а хід роботи видно в логах. Ключ ідемпотентності робить повтор `POST /api/vehicles` безпечним (одне авто, та сама відповідь, окремо для кожного користувача, 5xx не зберігаються). ShedLock із замком у PostgreSQL гарантує, що запланований метод виконується лише на одному з двох екземплярів.
