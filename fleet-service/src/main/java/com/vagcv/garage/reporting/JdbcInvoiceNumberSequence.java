package com.vagcv.garage.reporting;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class JdbcInvoiceNumberSequence implements InvoiceNumberSequence {

    private final JdbcClient jdbc;

    JdbcInvoiceNumberSequence(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long next() {
        return jdbc.sql("SELECT nextval('invoice_number_seq')").query(Long.class).single();
    }
}
