<#assign pageSize="A4 landscape"><!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
  <meta http-equiv="Content-Type" content="text/html; charset=UTF-8"/>
  <title>Звіт по автопарку</title>
  <#include "_styles.ftlh">
</head>
<body>
  <table class="head"><tr>
    <td><div class="brand">${view.company}</div><div class="muted">Звіт по автопарку</div></td>
    <td class="right"><div>Сформовано: ${view.generatedAt}</div><div class="muted">Виписав: ${view.preparedBy}. Відбір: ${view.filter}. Рядків: ${view.rowCount}</div></td>
  </tr></table>

  <table class="grid">
    <thead><tr>
      <th>№</th><th>ID</th><th>VIN</th><th>Марка</th><th>Модель</th><th>Рік</th>
      <th class="right">Пробіг, км</th><th class="right">Закупівля</th><th class="right">Ціна продажу</th><th class="right">Прибуток</th><th>Статус</th>
    </tr></thead>
    <tbody>
      <#list view.rows as r>
      <tr class="${r?is_even_item?then('even','odd')}">
        <td>${r.position}</td><td>${r.id}</td><td>${r.vin}</td><td>${r.brand}</td><td>${r.model}</td><td>${r.year}</td>
        <td class="right">${r.mileage}</td><td class="right">${r.purchasePrice}</td><td class="right">${r.targetPrice}</td><td class="right">${r.profit}</td><td>${r.status}</td>
      </tr>
      </#list>
      <tr class="total">
        <td colspan="7">Разом</td>
        <td class="right">${view.totalPurchase}</td><td class="right">${view.totalTarget}</td><td class="right">${view.totalProfit}</td><td></td>
      </tr>
    </tbody>
  </table>
</body>
</html>
