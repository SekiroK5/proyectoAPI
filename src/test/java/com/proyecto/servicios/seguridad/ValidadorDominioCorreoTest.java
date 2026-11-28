package com.proyecto.servicios.seguridad;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ValidadorDominioCorreoTest {

    @Test
    @DisplayName("Dominio inventado: se rechaza; dominio real: se acepta; la respuesta se guarda en caché")
    void dominios() {
        AtomicInteger consultas = new AtomicInteger();
        ValidadorDominioCorreo validador = new ValidadorDominioCorreo(true, dominio -> {
            consultas.incrementAndGet();
            return dominio.equals("gmail.com") ? ValidadorDominioCorreo.Resultado.EXISTE : ValidadorDominioCorreo.Resultado.NO_EXISTE;
        });

        assertThat(validador.problema("ana@gmail.com")).isNull();
        assertThat(validador.problema("ana@GMAIL.com")).isNull();
        assertThat(validador.problema("x@qwexyzasd.com")).isEqualTo(ValidadorDominioCorreo.MSG_DOMINIO);
        assertThat(consultas.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("Si el DNS no responde no se bloquea el registro, y se vuelve a intentar después")
    void sinRespuesta() {
        AtomicInteger consultas = new AtomicInteger();
        ValidadorDominioCorreo validador = new ValidadorDominioCorreo(true, dominio -> {
            consultas.incrementAndGet();
            return ValidadorDominioCorreo.Resultado.SIN_RESPUESTA;
        });

        assertThat(validador.problema("ana@empresa.mx")).isNull();
        assertThat(validador.problema("ana@empresa.mx")).isNull();
        assertThat(consultas.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("Desactivado por configuración: no consulta")
    void desactivado() {
        ValidadorDominioCorreo validador = new ValidadorDominioCorreo(false, dominio -> {
            throw new AssertionError("no debe consultar");
        });

        assertThat(validador.problema("x@noexiste.zz")).isNull();
    }
}
