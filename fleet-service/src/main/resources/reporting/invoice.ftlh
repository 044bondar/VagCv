<#assign pageSize="A4"><!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="uk">
<head>
  <meta http-equiv="Content-Type" content="text/html; charset=UTF-8"/>
  <title>Рахунок ${view.number}</title>
  <#include "_styles.ftlh">
</head>
<body>
  <table class="head"><tr>
    <td><div class="brand">${view.company}</div><div class="muted">Продаж автомобілів</div></td>
    <td class="right"><h1>Рахунок № ${view.number}</h1><div class="muted">Дата: ${view.issuedAt}</div></td>
  </tr></table>

  <h2>Автомобіль</h2>
  <table class="kv">
    <tr><td class="k">VIN</td><td>${view.vin}</td></tr>
    <tr><td class="k">Марка і модель</td><td>${view.brand} ${view.model}</td></tr>
    <tr><td class="k">Рік випуску</td><td>${view.year}</td></tr>
    <tr><td class="k">Пробіг</td><td>${view.mileage}</td></tr>
  </table>

  <h2>Позиції рахунку</h2>
  <table class="grid">
    <thead><tr>
      <th>№</th><th>Опис</th><th class="right">К-сть</th><th class="right">Ціна</th><th class="right">Сума</th>
    </tr></thead>
    <tbody>
      <#list view.lines as line>
      <tr>
        <td>${line.position}</td><td>${line.description}</td>
        <td class="right">${line.quantity}</td><td class="right">${line.unitPrice}</td><td class="right">${line.amount}</td>
      </tr>
      </#list>
    </tbody>
  </table>

  <table class="sum">
    <tr><td>Разом</td><td class="right">${view.subtotal}</td></tr>
    <#if view.discountAmount??>
    <tr><td>${view.discountLabel}</td><td class="right">${view.discountAmount}</td></tr>
    </#if>
    <tr><td>Сума без ПДВ</td><td class="right">${view.net}</td></tr>
    <tr><td>${view.vatLabel}</td><td class="right">${view.vatAmount}</td></tr>
    <tr class="grand"><td>До сплати</td><td class="right">${view.total}</td></tr>
  </table>

  <div class="note">Документ сформовано автоматично. Виписав: ${view.preparedBy}.</div>
</body>
</html>
