<#-- Спільні стилі всіх документів. Підключається через <#include "_styles.ftlh">.
     Перед підключенням шаблон може задати <#assign pageSize="A4 landscape">. -->
<style type="text/css">
  @page {
    size: ${pageSize!"A4"};
    margin: 16mm 14mm 18mm 14mm;
    @bottom-center { content: "Сторінка " counter(page) " з " counter(pages); font-family: 'DejaVu Sans', sans-serif; font-size: 8pt; color: #666666; }
    @bottom-right { content: "${(view.company)!""}"; font-family: 'DejaVu Sans', sans-serif; font-size: 8pt; color: #666666; }
  }
  body { font-family: 'DejaVu Sans', sans-serif; font-size: 9.5pt; color: #1b1b1b; }
  h1 { font-size: 17pt; margin: 0 0 2mm 0; color: #14365d; }
  h2 { font-size: 11pt; margin: 6mm 0 2mm 0; color: #14365d; border-bottom: 0.4mm solid #14365d; padding-bottom: 1mm; }
  .muted { color: #666666; }
  .right { text-align: right; }
  .center { text-align: center; }
  .head { width: 100%; border-collapse: collapse; margin-bottom: 4mm; }
  .head td { vertical-align: top; padding: 0; }
  .brand { font-size: 13pt; font-weight: bold; color: #14365d; }
  table.grid { width: 100%; border-collapse: collapse; }
  table.grid th { background-color: #14365d; color: #ffffff; text-align: left; padding: 1.6mm 2mm; font-size: 9pt; }
  table.grid td { padding: 1.4mm 2mm; border-bottom: 0.2mm solid #cfd6de; }
  table.grid tr { page-break-inside: avoid; }
  table.grid thead { display: table-header-group; }
  table.grid tr.even td { background-color: #f3f6f9; }
  table.grid tr.total td { font-weight: bold; border-top: 0.5mm solid #14365d; background-color: #e8eef5; }
  table.kv { width: 100%; border-collapse: collapse; }
  table.kv td { padding: 1.4mm 2mm; border-bottom: 0.2mm solid #cfd6de; }
  table.kv td.k { width: 38%; color: #555555; }
  table.sum { width: 70mm; border-collapse: collapse; margin-left: 112mm; margin-top: 4mm; }
  table.sum td { padding: 1.3mm 2mm; }
  table.sum tr.grand td { font-weight: bold; font-size: 11pt; border-top: 0.5mm solid #14365d; }
  .note { margin-top: 10mm; font-size: 8pt; color: #666666; }
</style>
