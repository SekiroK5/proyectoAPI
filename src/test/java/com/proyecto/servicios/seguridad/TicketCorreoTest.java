package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.service.impl.TicketPago;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class TicketCorreoTest {

    private static TicketPago.Ticket ticket(EstatusTransaccion estatus, String leyenda) {
        return new TicketPago.Ticket("a@b.com", "Ana", estatus, "CFE", "Luz", new BigDecimal("99.50"),
                LocalDateTime.of(2026, 11, 27, 9, 5), "UPC1", null, null, "123", null, null,
                "1234567890123456", estatus == EstatusTransaccion.RECHAZADA ? "-1" : null, "GestoPago rechazó el pago.", leyenda);
    }

    @Test
    @DisplayName("Ticket rechazado: muestra la leyenda escapada, el motivo, la devolución y la cuenta enmascarada")
    void html_rechazado() {
        TicketPago.Ticket t = ticket(EstatusTransaccion.RECHAZADA, "Válido <b>30 días</b>");

        String html = EnvioCorreo.htmlTicket(t, EnvioCorreo.VistaTicket.de(t.estatus()));

        assertThat(html).contains("Pago rechazado").contains("Información del producto")
                .contains("Válido &lt;b&gt;30 días&lt;/b&gt;").contains("•••• 3456")
                .contains("El importe se devolvió a tu cuenta.").doesNotContain("1234567890123456");
        assertThat(html.indexOf("Código de rechazo")).isGreaterThan(html.indexOf("Cuenta de cargo"));
    }

    @Test
    @DisplayName("Ticket en texto plano y asuntos por estatus")
    void texto_y_asuntos() {
        TicketPago.Ticket t = ticket(EstatusTransaccion.RECHAZADA, "Conserve su ticket.");

        assertThat(EnvioCorreo.textoTicket(t, EnvioCorreo.VistaTicket.de(t.estatus())))
                .contains("Pago rechazado").contains("Conserve su ticket.").contains("Referencia: 123")
                // El codigo de rechazo va justo debajo de la cuenta de cargo
                .contains("Cuenta de cargo: •••• 3456\nCódigo de rechazo: -1\n");
        assertThat(EnvioCorreo.VistaTicket.de(EstatusTransaccion.APLICADA).asunto()).contains("exitoso");
        assertThat(EnvioCorreo.VistaTicket.de(EstatusTransaccion.PENDIENTE_CONFIRMACION).asunto()).contains("en proceso");
    }

    @Test
    @DisplayName("Modo desarrollo (sin SMTP): no falla y no envía")
    void sinSmtp() {
        EnvioCorreo envio = new EnvioCorreo(new org.springframework.beans.factory.support.StaticListableBeanFactory()
                .getBeanProvider(org.springframework.mail.javamail.JavaMailSender.class), "");

        assertThat(envio.enviarTicket(ticket(EstatusTransaccion.APLICADA, null))).isTrue();
    }
}
