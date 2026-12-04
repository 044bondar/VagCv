# Лабораторна робота №11. Аудит змін та пакетна обробка (Spring Batch)

**Проєкт:** VAG.CV Fleet & Garage Platform
**Студент:** _ПІБ, група_ (заповніть)
**Гілка:** `lab-11-auditing-batch`
**Звіти інших робіт:** [ЛР 1](docs/reports/lab-01.md), [ЛР 6](docs/reports/lab-06.md), [ЛР 7](docs/reports/lab-07.md), [ЛР 9](docs/reports/lab-09.md), [ЛР 10](docs/reports/lab-10.md)

---

## 1. Мета роботи

1. Автоматично фіксувати **хто і коли** створив чи змінив запис (Spring Data Auditing + `AuditorAware`).
2. Зберігати **повну історію версій** запису (Hibernate Envers) і показувати її адміністратору.
3. Масово завантажувати дані з CSV пакетною задачею (**Spring Batch**, chunk-oriented): із валідацією, пропуском поганих рядків, повторним запуском і захистом від зловмисних імен файлів.
4. Усі нові таблиці (Envers, Spring Batch, версіонування) створювати **міграціями Liquibase**, а не автоматично.

## 2. Архітектура

```mermaid
flowchart LR
    subgraph HTTP
      U[Користувач JWT] --> API[REST /api/vehicles ...]
      A[ADMIN] --> IMP[POST /api/admin/imports/vehicles]
      A --> HIS[GET /api/admin/vehicles/id/history]
    end
    API --> SVC[VehicleService] --> JPA[(vehicles)]
    JPA -. AuditingEntityListener .-> AUD[created_by / updated_by<br/>created_at / updated_at]
    JPA -. Envers .-> ENV[(vehicles_aud + revinfo)]
    JPA -. тригер БД .-> TRG[(vehicle_versions)]
    IMP --> L[async JobLauncher] --> JOB
    subgraph JOB[vehicleImportJob, потік vehicle-import-N]
      R[FlatFileItemReader<br/>CSV] --> P[VehicleImportProcessor<br/>валідація, create/update/filter] --> W[JpaItemWriter]
    end
    W --> JPA
    JOB -.-> BT[(BATCH_* таблиці)]
    Q[Quartz jobs] -->|SystemIdentity.runAs| SVC
```

**Хто автор?** Одне джерело правди: `CurrentAuditor` читає `SecurityContext`. Його використовують і Spring Data (`created_by`, `updated_by`), і Envers (`revinfo.username`). У HTTP-запиті це користувач із JWT (`preferred_username`), у Quartz-завданнях і в імпорті - явна системна особа (`system:...`).

## 3. Відповідність вимогам лабораторної

| № | Вимога | Реалізація |
|---|---|---|
| 1 | Поля `createdAt/createdBy/updatedAt/updatedBy` на **трьох** сутностях через Spring Data Auditing + `AuditorAware` | Суперклас `audit/AuditableEntity` (`@MappedSuperclass`, `@EntityListeners(AuditingEntityListener)`, `@CreatedDate/@CreatedBy/@LastModifiedDate/@LastModifiedBy`). Його успадковують `Vehicle`, `RepairReminder`, `FleetSnapshot`. `AuditingConfig` (`@EnableJpaAuditing`) підключає `CurrentAuditor` та `DateTimeProvider` на базі `Clock` застосунку. Сервіси більше **не** виставляють ці поля вручну (прибрано `VehicleService.touch`) |
| 2 | Користувач із `SecurityContext` | `CurrentAuditor.getCurrentAuditor()` -> `Authentication.getName()` (для JWT це `preferred_username`) |
| 3 | Сценарій «користувача немає» | Політика **fail-closed**: без автентифікованого користувача `CurrentAuditor` кидає `MissingAuditorException`, транзакція відкочується, жодного запису без автора (поля `created_by/updated_by` ще й `NOT NULL`). Фоновий код має явну особу: `SystemIdentity.runAs(...)` (`system:stale-repair-job`, `system:fleet-snapshot-job`, `system:batch-import`), яка після виконання **завжди** відновлює попередній контекст. Перевіряють `CurrentAuditorTest`, `SystemIdentityTest` |
| 4 | Hibernate Envers: кожна версія, автор, час; одне неважливе поле `@NotAudited` з поясненням | `@Audited` на `Vehicle` (та суперкласі). Кастомна ревізія `AuditRevision` (`revinfo`: `rev`, `revtstmp`, `username`) заповнюється `AuditRevisionListener` з того ж `CurrentAuditor`. **`@NotAudited` на `updatedAt`:** значення завжди збігається з часом ревізії (`revinfo.revtstmp`), тому дублювати його в кожному рядку історії немає сенсу, а будь-яка зміна лише цього поля не повинна створювати «порожню» версію |
| 5 | Ендпоінт історії для ADMIN | `GET /api/admin/vehicles/{id}/history`: правило `/api/admin/**` -> `hasRole('ADMIN')` у `SecurityFilterChain` **і** `@PreAuthorize` на `VehicleHistoryService.history` (друга лінія захисту) |
| 6 | Chunk-oriented job імпорту CSV: reader, processor, writer, розмір chunk із конфігурації | `batch/ImportJobConfig`: `FlatFileItemReader` -> `VehicleImportProcessor` -> `JpaItemWriter`; `garage.import.chunk-size` в `application.yml` |
| 7 | Processor: валідація; створює нові, оновлює наявні, незмінені відфільтровує (`null`) | `VehicleImportProcessor`: ті самі правила Bean Validation, що й у REST (`VehicleRequestDto`); пошук за VIN; новий -> `IN_REPAIR`; є й дані інші -> оновлення; ті самі -> `return null` (лічильник *filter*). Додатково: проданий (`SOLD`) імпортом не змінюється, дубль VIN у файлі відхиляється |
| 8 | Погані рядки пропускаються з лімітом; кожен пропуск у лог із номером рядка й причиною | `faultTolerant().skip(FlatFileParseException).skip(InvalidVehicleRowException).skipLimit(garage.import.skip-limit)`; `ImportSkipListener` пише `IMPORT SKIP row=N stage=read/process reason="..."`. Понад ліміт -> крок `FAILED` |
| 9 | Імпорт працює під власною особою, видимою в аудиті | `ImportIdentityListener` (`JobExecutionListener`) ставить `system:batch-import` у `SecurityContext` потоку job-а. Тож `created_by/updated_by` і `revinfo.username` = `system:batch-import`. Хто натиснув кнопку, видно в параметрі job-а `requestedBy` |
| 10 | REST-запуск: 202 + id виконання; окремий ендпоінт статусу з лічильниками | `POST /api/admin/imports/vehicles?file=...` -> **202 Accepted**, заголовок `Location`, тіло `{executionId, ...}`; запуск асинхронний (`TaskExecutorJobLauncher` + `SimpleAsyncTaskExecutor`). `GET /api/admin/imports/{executionId}` -> статус і лічильники **read / written / filtered / skipped** (з `readSkipped/processSkipped/writeSkipped`, `commits`, `rollbacks`) |
| 11 | Повторний імпорт того самого файлу -> 409; параметр для свідомого повтору | Ідентичність `JobInstance` = `file` + `fileHash` (SHA-256 вмісту), обидва *identifying*. Той самий файл із тим самим вмістом -> `JobInstanceAlreadyCompleteException` -> **409**. `rerun=true` додає *identifying*-параметр `rerunId` (UUID), і це новий `JobInstance`. Змінений файл має інший hash, тож дозволений |
| 12 | Захист імені файлу від path traversal | `ImportFileResolver`: (1) білий список `^[A-Za-z0-9][A-Za-z0-9_-]{0,79}\.csv$` (жодних `/ \ .. : %` і NUL); (2) `normalize()` + `startsWith(baseDir)`; (3) `toRealPath()` проти symlink-ів. Клієнт передає лише ім'я, шлях будуємо ми. Некоректне -> **400**, відсутній -> 404; у повідомленнях немає серверних шляхів. Перевірка повторюється в reader-і (захист у глибину) |
| 13 | Таблиці Spring Batch і аудиту через міграції | Liquibase `006` (колонки аудиту), `007` (`revinfo`, `vehicles_aud`), `008` (`BATCH_*` + послідовності, файл `sql/spring-batch-postgres.sql`). `spring.batch.jdbc.initialize-schema=never`, `hibernate.ddl-auto=none` |
| 14* | Бонус: версіонування сутності функціями й тригерами БД | Liquibase `009`: таблиця `vehicle_versions`, **тригер** `trg_vehicle_versioning` (AFTER INSERT/UPDATE/DELETE на `vehicles`) із функцією PL/pgSQL `fn_vehicle_versioning()` (нумерує версії, advisory-lock на авто) та SQL-функція `fn_vehicle_at(id, timestamptz)` («стан авто на момент часу»). Ендпоінти `/db-versions` і `/db-versions/at` |

## 4. Рішення, які варто пояснити

**Чому дві історії (Envers і тригер)?** Envers працює в Hibernate: він бачить лише зміни, зроблені через застосунок. Тригер БД бачить усе, зокрема ручний `UPDATE` у `psql` (у такому разі `db_user` показує, хто змінив, а `changed_by` лишається значенням `updated_by` рядка).

**Скільки сутностей під Envers?** Лише `Vehicle`: це бізнес-дані, які людина редагує і чию історію треба відновлювати. `RepairReminder` та `FleetSnapshot` створюють планувальні завдання, історія для них дублювала б їхні `created_*`.

**Існуючі дані.** Міграція `006` заповнює нові колонки: `created_by/updated_by = 'migration'` (для `vehicles` береться наявне значення), дати з наявних колонок. Міграція `007` створює початкову ревізію `migration` для вже наявних авто, щоб історія не починалася «з порожнечі». Міграція `009` дописує базову версію (`I`) у `vehicle_versions`.

**Skip, chunk і транзакції.** Один chunk = одна транзакція: `chunk-size` рядків читаються, обробляються й записуються разом. Якщо в chunk-у є поганий рядок, крок відкочує chunk і проходить його **по одному елементу**, пропускаючи лише поганий (тому в статусі видно `rollbacks`). Через цю повторну обробку processor запам'ятовує VIN разом із номером рядка (мапа, а не множина): той самий рядок може пройти вдруге, а інший рядок із тим самим VIN відхиляється як дубль.

**Чому `requestedBy` не в аудиті даних?** Вимога 9 каже, що імпорт має власну особу. Тож у даних автор `system:batch-import`, а ініціатор запуску зберігається окремо як параметр job-а (`BATCH_JOB_EXECUTION_PARAMS`).

**Перезапуск.** Якщо запуск завершився `FAILED` (наприклад, перевищено ліміт), повторний `POST` того самого файлу не дає 409, а **продовжує** той самий `JobInstance` з місця збою (стан reader-а в `BATCH_STEP_EXECUTION_CONTEXT`). 409 лише для вже `COMPLETED`.

**Налаштування** (`application.yml`, секція `garage.import`): `directory` (змінна `IMPORT_DIR`), `chunk-size: 5`, `skip-limit: 3`.

## 5. Тести

| Клас | Що перевіряє |
|---|---|
| `CurrentAuditorTest` | Ім'я автентифікованого користувача; порожній контекст, anonymous і неавтентифікований токен -> `MissingAuditorException` (сценарій «немає користувача») |
| `SystemIdentityTest` | Фоновий код бачить системну особу; контекст відновлюється, навіть якщо дія впала; не «протікає» в потік пулу |
| `AuditableEntitiesTest` | Усі три сутності успадковують `AuditableEntity`; анотації аудиту; `Vehicle` під Envers, `updatedAt` виключено; час аудиту береться з `Clock` |
| `VehicleHistoryServiceTest` | Перелік змінених полів між версіями; перша версія; запис про видалення зберігає автора |
| `ImportFileResolverTest` | понад 20 небезпечних імен (`../`, `..\`, абсолютні шляхи, `%2e%2e`, NUL, диск `C:`, `file://`, не `.csv` тощо) -> відхилено; symlink назовні -> відхилено; відсутній файл -> 404; повідомлення без серверних шляхів |
| `VehicleCsvLineMapperTest` | Розбір рядка, номер рядка, нечислове значення, неправильна кількість колонок |
| `VehicleImportProcessorTest` | Create / update / filter (`null`) / `SOLD` не змінюється / правила валідації / дубль VIN у файлі (і повторна обробка того самого рядка) |
| `ImportStepSkipTest` | Справжній chunk-крок без БД: лічильники (read, skip, filter, write), пропуски до ліміту, `FAILED` понад ліміт, кожен пропуск у лозі з номером рядка й причиною, ідентичність параметрів job-а |
| тести ЛР 1-10 | без змін (оновлено лише конструктор `VehicleResponseDto`) |

## 6. Запуск і перевірка

```
docker compose up -d            # PostgreSQL + Keycloak
```

Запустіть `GarageApplication` зі змінною середовища `IMPORT_DIR` = повний шлях до `fleet-service\import-data`. Postman-колекція: `postman/vagcv-garage-lab11.postman_collection.json` (папка 0 - токени, потім 11a, 11b, 11c). У кожного запиту є тести Postman, тож результат видно зеленими галочками.

Файли для імпорту (`fleet-service/import-data/`):

| Файл | Призначення | Очікуваний результат |
|---|---|---|
| `vehicles-1.csv` | 6 коректних нових авто | `COMPLETED`: read 6, written 6 |
| `vehicles-2-with-errors.csv` | 1 без змін, 1 змінений, 1 нове, 3 погані рядки (4, 5, 6) | `COMPLETED`: read 4, filtered 1, written 2, skipped 3 (readSkipped 2, processSkipped 1) |
| `vehicles-3-too-many-errors.csv` | 5 поганих рядків | `FAILED`: перевищено `skip-limit` |

Приклад логу пропусків (`vehicles-2-with-errors.csv`):

```
IMPORT SKIP row=5 stage=read reason="malformed row: For input string: "abc"" input="WBAXXXXXXXX200008,BMW,320d,abc,..."
IMPORT SKIP row=6 stage=read reason="malformed row: Incorrect number of tokens found in record: expected 7 actual 5" ...
IMPORT SKIP row=4 stage=process vin=SHORTVIN reason="VIN must be exactly 17 characters: digits and capital letters, without I, O, Q"
```

**Перевірка в БД** (PowerShell):

```
docker exec vagcv-postgres psql -U garage -d garage -c "SELECT vin, created_by, updated_by, created_at FROM vehicles ORDER BY id DESC LIMIT 8;" -c "SELECT rev, username, revtype, id FROM vehicles_aud a JOIN revinfo r USING (rev) ORDER BY rev DESC LIMIT 8;" -c "SELECT job_execution_id, status, exit_code FROM batch_job_execution ORDER BY 1;"
```

Очікується: авто з імпорту мають `system:batch-import`, а створені через REST - `mechanic_user` / `admin_user`.

## 7. Підтвердження роботи

Збірку й автоматичні тести виконує `mvn verify` з кореня (усі модулі `SUCCESS`). Поведінку кожної вимоги підтверджують тести з розділу 5 та Postman-колекція (кожен запит має перевірки):

| Вимога | Чим підтверджено |
|---|---|
| 1-2 Поля аудиту й автор із SecurityContext | `AuditableEntitiesTest`, `CurrentAuditorTest`; Postman 11a-1, 11a-2 (`createdBy` лишається, `updatedBy` змінюється) |
| 3 Немає користувача | `CurrentAuditorTest.noUserAtAll_isRejected`, `SystemIdentityTest` |
| 4-5 Envers і історія для ADMIN | `VehicleHistoryServiceTest`; Postman 11a-4 (3 версії з авторами), 11a-5 (403 для механіка) |
| 6-8 Job, processor, skip | `VehicleImportProcessorTest`, `ImportStepSkipTest`; Postman 11b-6/7 |
| 9 Власна особа імпорту | запит у БД (розділ 6): `system:batch-import` |
| 10 202 + статус | Postman 11b-1/2 |
| 11 409 і `rerun` | Postman 11b-3 (409), 11b-4/5 (202, усі 6 відфільтровано) |
| 12 Path traversal | `ImportFileResolverTest`; Postman 11c (усі 400) |
| 13 Міграції | журнал Liquibase (`databasechangelog`: `006`-`009`); `ddl-auto=none` |
| 14 Тригер | Postman 11a-6/7 |

Скріншот збірки: `docs/screenshots/lab-11/01-mvn-verify-success.png`.

## 8. Висновки

Автор і час кожної зміни тепер проставляє інфраструктура (Spring Data Auditing), а не код сервісів; без відомого користувача запис не проходить. Повна історія версій авто доступна адміністратору через Envers, а тригер БД додатково ловить зміни повз застосунок. Пакетний імпорт CSV працює в chunk-транзакціях, відфільтровує незмінене, пропускає поганий рядок із записом номера й причини в лог (до ліміту), виконується асинхронно під власною особою, не дає повторно завантажити той самий файл (409) і не дозволяє вийти за межі теки імпорту. Усі таблиці створено міграціями Liquibase.
