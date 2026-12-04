<#assign pageSize="A4"><!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
  <meta http-equiv="Content-Type" content="text/html; charset=UTF-8"/>
  <title>Картка автомобіля ${view.vin}</title>
  <#include "_styles.ftlh">
</head>
<body>
  <table class="head"><tr>
    <td><div class="brand">${view.company}</div><div class="muted">Автопарк</div></td>
    <td class="right"><h1>Картка автомобіля</h1><div class="muted">Сформовано: ${view.issuedAt}</div></td>
  </tr></table>

  <h2>Основні дані</h2>
  <table class="kv">
    <tr><td class="k">Номер у системі</td><td>${view.id}</td></tr>
    <tr><td class="k">VIN</td><td>${view.vin}</td></tr>
    <tr><td class="k">Марка і модель</td><td>${view.brand} ${view.model}</td></tr>
    <tr><td class="k">Рік випуску</td><td>${view.year}</td></tr>
    <tr><td class="k">Пробіг</td><td>${view.mileage}</td></tr>
    <tr><td class="k">Статус</td><td>${view.status}</td></tr>
  </table>

  <h2>Фінанси</h2>
  <table class="kv">
    <tr><td class="k">Ціна закупівлі</td><td>${view.purchasePrice}</td></tr>
    <tr><td class="k">Цільова ціна продажу</td><td>${view.targetPrice}</td></tr>
    <tr><td class="k">Очікуваний прибуток</td><td>${view.expectedProfit}</td></tr>
  </table>

  <h2>Хто і коли вносив зміни</h2>
  <table class="kv">
    <tr><td class="k">Створено</td><td>${view.createdAt}, ${view.createdBy}</td></tr>
    <tr><td class="k">Остання зміна</td><td>${view.updatedAt}, ${view.updatedBy}</td></tr>
  </table>

  <div class="note">Документ сформовано автоматично. Виписав: ${view.preparedBy}.</div>
</body>
</html>
