package com.proyecto.servicios.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class RangosIngresoTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    @DisplayName("El ingreso real debe caer dentro del rango elegido")
    void dentroDelRango() {
        assertThat(RangosIngreso.dentro(d("30000.00"), d("25000.00"))).isTrue();
        assertThat(RangosIngreso.dentro(d("30000.00"), d("20001.00"))).isTrue();
        assertThat(RangosIngreso.dentro(d("30000.00"), d("30000.00"))).isTrue();
        assertThat(RangosIngreso.dentro(d("30000.00"), d("20000.00"))).isFalse();
        assertThat(RangosIngreso.dentro(d("30000.00"), d("30000.01"))).isFalse();
        assertThat(RangosIngreso.dentro(d("10000.00"), d("1.00"))).isTrue();
        assertThat(RangosIngreso.dentro(d("1000000.00"), d("250000.00"))).isTrue();
        assertThat(RangosIngreso.dentro(d("1000000.00"), d("90000.00"))).isFalse();
        assertThat(RangosIngreso.dentro(d("12345.00"), d("12000.00"))).isFalse();
    }
}
