package com.proyecto.servicios.handler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RechazoGestoPagoTest {

    @Test
    @DisplayName("Con autorizacion -1 el mensaje muestra solo el codigo de rechazo -1")
    void muestraSoloMenosUno() {
        assertThat(RechazoGestoPago.de("55").mensaje("-1"))
                .endsWith("Código de rechazo: -1.")
                .doesNotContain("GP-", "55");
    }

    @Test
    @DisplayName("Sin autorizacion -1 no se muestra ningun codigo")
    void sinMenosUnoNoHayCodigo() {
        assertThat(RechazoGestoPago.de("70").mensaje("0")).doesNotContain("Código", "70");
        assertThat(RechazoGestoPago.de("70").mensaje(null)).doesNotContain("Código", "70");
    }
}
