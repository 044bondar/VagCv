# VAG.CV Fleet & Garage Platform — Лабораторна робота №12. Звітність (FreeMarker + PDF)

**Студент:** _ПІБ, група_ (заповніть)
**Гілка:** `lab-12-reporting`
**Попередні звіти:** [ЛР 1](docs/reports/lab-01.md) · [ЛР 6](docs/reports/lab-06.md) · [ЛР 7](docs/reports/lab-07.md) · [ЛР 9](docs/reports/lab-09.md) · [ЛР 10](docs/reports/lab-10.md) · [ЛР 11](docs/reports/lab-11.md)

---

## 1. Мета

Генерувати друковані документи: рахунок і картку авто (HTML-шаблон → PDF), адміністративний PDF-звіт по автопарку з ліміт­ом рядків, потоковий CSV-експорт, і гарантувати, що виданий документ **зберігається** та після перезапуску віддається той самий, а не створюється заново.

## 2. Архітектура

```mermaid
flowchart LR
  C[Клієнт] --> RC[ReportRestController]
  RC --> VDS[VehicleDocumentService]
  RC --> FRS[FleetReportService]
  RC --> CSV[FleetCsvExporter]
  VDS --> VF[ReportViewFactory<br/>View-DTO]
  FRS --> VF
  VF --> CALC[InvoiceCalculator + ReportFormats<br/>суми, дати, зона - у Java]
  VDS --> PR[PdfRenderer]
  FRS --> PR
  PR --> FM[FreeMarker .ftlh<br/>_styles через #include]
  PR --> PDF[openhtmltopdf + DejaVu Sans]
  VDS <--> GD[(generated_documents<br/>bytea + sha256)]
  CSV --> DB[(vehicles, курсор fetchSize)]
```

Пакет `com.vagcv.garage.reporting`, шаблони `src/main/resources/reporting/`, шрифти `src/main/resources/fonts/`.

## 3. Відповідність вимогам завдання

| № | Вимога | Реалізація |
|---|--------|-----------|
| 1 | FreeMarker + openhtmltopdf, версію перевірити на Maven Central | `org.freemarker:freemarker` (версія з BOM Spring Boot 3.4.1 = 2.3.33); `io.github.openhtmltopdf:openhtmltopdf-pdfbox:1.1.100` (актуальна гілка; стара `com.openhtmltopdf` зупинилась на 1.0.10 у 2021 р.). Версія винесена у `<openhtmltopdf.version>` у `fleet-service/pom.xml` |
| 2 | Шаблон документа: шапка, таблиця рядків, підсумок; стилі в окремому файлі через `#include` | `invoice.ftlh`, `vehicle-card.ftlh`, `fleet-report.ftlh`; стилі — `_styles.ftlh` (`<#include "_styles.ftlh">`) |
| 3 | Шаблон отримує окремий DTO, не сутність; дати, зона, знижки, суми — у Java | `InvoiceView`, `VehicleCardView`, `FleetReportView` (усі поля — готові рядки); `ReportViewFactory`, `InvoiceCalculator`, `ReportFormats` (зона `Europe/Kyiv` з конфігу). У шаблонах немає арифметики |
| 4 | Українська читається; шрифт вбудований; наявність перевіряється на старті | DejaVu Sans (regular+bold) у `fonts/`, вбудовується в PDF. `PdfFonts` — bean, у конструкторі перевіряє наявність файлів і всі літери укр. алфавіту (вкл. Ґ Є І Ї); інакше застосунок не стартує |
| 5 | Адмін-PDF зі списком; номери сторінок і шапка таблиці на кожній сторінці; ліміт рядків з конфігу → зрозуміла помилка | `GET /api/admin/reports/vehicles.pdf[?status=]`; CSS `@page` + `counter(page)/counter(pages)`, `thead { display: table-header-group }`; `garage.reporting.max-report-rows` → **422** ProblemDetail (`rows`, `limit`) до читання даних |
| 6 | Помилка шаблону/рендеру не дає напівпорожнього файлу | `PdfRenderer` будує HTML і PDF повністю в пам'яті, байти повертає лише після успіху; FreeMarker `RETHROW_HANDLER`; `ReportRenderException` → **500** ProblemDetail без подробиць, повна причина в лозі. Зламаний документ не зберігається |
| 7 | Ще один PDF, збережений для ідемпотентності | Рахунок `POST /api/vehicles/{id}/invoice` + заголовок `Idempotency-Key`; таблиця `generated_documents` (bytea, sha256, унікальність `doc_type+vehicle_id+idem_key`), номер рахунку з послідовності `invoice_number_seq` |
| 8 | Перезапуск і демонстрація, що документ віддається, а не генерується знов | Див. розділ 5: однаковий `X-Invoice-Number` і `X-Document-Sha256`, `X-Document-Replayed: true`, у лозі `Invoice replay ... nothing generated`, у БД один рядок |

Бонус (user story): `GET /api/admin/reports/vehicles.csv` — CSV потоком (`StreamingResponseBody`, курсор `fetchSize=500`, BOM для Excel, роздільник `;` з конфігу, екранування лапок/переносів і захист від формул `= + - @`). Пам'ять не росте з розміром таблиці, ліміту рядків немає.

## 4. Рішення, які варто пояснити

- **Ідемпотентність у БД, а не в пам'яті**: unique-індекс переживає перезапуск і працює між кількома екземплярами; при гонці двох однакових запитів переможець визначається індексом, програвший віддає документ переможця.
- **Номер рахунку витрачається лише при створенні**: replay послідовність не чіпає.
- **Автоекранування `.ftlh`**: марка/модель з БД не можуть зламати XHTML (тест із `A&B <i>`).
- **`ALLOWS_NOTHING_RESOLVER`**: шаблон не може створювати довільні Java-об'єкти (`?new`).
- **Ліміт перевіряється двічі**: `count` до читання і розмір вибірки після (дані могли змінитись між запитами).

## 5. Демонстрація (п. 8)

1. `POST /api/vehicles/1/invoice` з `Idempotency-Key: demo-invoice-1` → **201**, `X-Document-Replayed: false`, запам'ятати `X-Invoice-Number` і `X-Document-Sha256`.
2. Зупинити й знову запустити `GarageApplication`.
3. Той самий запит → **200**, `X-Document-Replayed: true`, **той самий** номер і sha256; у лозі `Invoice replay`, без нового рендеру.
4. `SELECT count(*) FROM generated_documents;` → 1.

Скріншот збірки: `docs/screenshots/lab-12/01-mvn-verify-success.png`.

## 6. Тести

`InvoiceCalculatorTest`, `ReportFormatsTest`, `PdfFontsTest` (шрифт відсутній / не шрифт), `PdfRendererTest` (реальний рендер, українські літери читаються з PDF назад, кілька сторінок + «Сторінка 2» + шапка таблиці, зламаний шаблон, зламана розмітка), `VehicleDocumentServiceTest` (другий виклик не рендерить, різні ключі, валідація ключа, збій рендеру нічого не зберігає), `FleetReportServiceTest` (ліміт до читання/рендеру), `FleetCsvExporterTest`.

## 7. Запуск

```
docker compose up -d
mvn verify
```
Postman: `postman/vagcv-garage-lab12.postman_collection.json`. Налаштування — `garage.reporting.*` у `fleet-service/src/main/resources/application.yml`.
