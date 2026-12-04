package com.vagcv.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MarketCatalogTest {

    private final MarketCatalog catalog = new MarketCatalog();

    @Test
    void referenceYearGivesReferencePrice() {
        assertThat(catalog.find("Volkswagen", "Golf", 2015)).get()
                .satisfies(p -> assertThat(p.price()).isEqualByComparingTo("6200.00"));
    }

    @Test
    void olderCarIsCheaper() {
        // 2012: 3 роки старше еталона -> -12%
        assertThat(catalog.find("volkswagen", "golf", 2012)).get()
                .satisfies(p -> assertThat(p.price()).isEqualByComparingTo("5456.00"));
    }

    @Test
    void unknownModelIsEmpty() {
        assertThat(catalog.find("Lada", "Niva", 2015)).isEmpty();
    }

    @Test
    void invalidYearIsRejected() {
        assertThatThrownBy(() -> catalog.find("Audi", "A4", 1900)).isInstanceOf(IllegalArgumentException.class);
    }
}
