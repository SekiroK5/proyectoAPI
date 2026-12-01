package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.enums.Catalogos.PropositoCodigo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class EnvioCorreoBrevoTest {

    @Test
    @DisplayName("Con llave de Brevo envía por su API: remitente Cobalto, destinatario, asunto, HTML y texto")
    @SuppressWarnings("unchecked")
    void enviaPorBrevo() {
        AtomicReference<String> llave = new AtomicReference<>();
        AtomicReference<Map<String, Object>> cuerpo = new AtomicReference<>();
        EnvioCorreo envio = new EnvioCorreo(new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class),
                "pagora.app@gmail.com", "llave-de-prueba", (k, c) -> {
                    llave.set(k);
                    cuerpo.set(c);
                });

        assertThat(envio.configurado()).isTrue();
        assertThat(envio.enviarCodigo("ana@correo.com", "Ana", "123456", 15, PropositoCodigo.INICIO_SESION)).isTrue();

        assertThat(llave.get()).isEqualTo("llave-de-prueba");
        Map<String, Object> c = cuerpo.get();
        assertThat((Map<String, String>) c.get("sender")).containsEntry("name", "Cobalto").containsEntry("email", "pagora.app@gmail.com");
        assertThat((List<Map<String, String>>) c.get("to")).first().satisfies(d -> assertThat(d).containsEntry("email", "ana@correo.com"));
        assertThat(c.get("subject")).isEqualTo("Tu código para iniciar sesión en Cobalto");
        assertThat(((String) c.get("htmlContent")).replaceAll("<[^>]+>", "").replaceAll("&nbsp;|\\s", "")).contains("123456");
        assertThat((String) c.get("textContent")).contains("123456");
    }

    @Test
    @DisplayName("Si Brevo falla, el envío devuelve false (la API puede pedir reintentar)")
    void brevoFalla() {
        EnvioCorreo envio = new EnvioCorreo(new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class),
                "pagora.app@gmail.com", "llave", (k, c) -> {
                    throw new IllegalStateException("sin red");
                });

        assertThat(envio.enviarCodigo("ana@correo.com", "Ana", "123456", 15, PropositoCodigo.OPERACION)).isFalse();
    }

    @Test
    @DisplayName("Sin llave de Brevo ni SMTP: modo desarrollo (no envía, no falla)")
    void sinConfiguracion() {
        EnvioCorreo envio = new EnvioCorreo(new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class), "", "", (EnvioCorreo.ClienteBrevo) null);

        assertThat(envio.configurado()).isFalse();
        assertThat(envio.enviarCodigo("ana@correo.com", "Ana", "123456", 15, PropositoCodigo.OPERACION)).isTrue();
    }
}
