package com.vagcv.garage.reporting;

/** Наступний порядковий номер рахунку (послідовність БД invoice_number_seq; зручно підміняти в тестах). */
public interface InvoiceNumberSequence {
    long next();
}
