package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.ComprobanteResponse;
import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.repository.sf.TransaccionRepository;
import com.proyecto.servicios.seguridad.EnvioCorreo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ComprobanteServiceTest {

    private static TicketPago.Ticket rechazado() {
        return new TicketPago.Ticket("a@b.com", "Ana", EstatusTransaccion.RECHAZADA, "CFE", "Pago de luz",
                new BigDecimal("450.00"), LocalDateTime.of(2026, 12, 1, 10, 42), "UPC123", null, null, "0257203",
                null, null, "4152313812345678", "-1", "El proveedor rechazó la operación. No se realizó ningún cargo.",
                "Verifique que su recibo no esté vencido.");
    }

    @Test
    @DisplayName("El comprobante es el mismo ticket del correo: motivo, leyenda, código -1 y su HTML")
    void mismoTicketQueElCorreo() {
        TicketPago.Ticket t = rechazado();

        ComprobanteResponse c = ComprobanteService.aRespuesta(t);

        assertThat(c.titulo()).isEqualTo("Pago rechazado");
        assertThat(c.motivo()).contains("rechazó la operación");
        assertThat(c.leyenda()).isEqualTo("Verifique que su recibo no esté vencido.");
        assertThat(c.importeDevuelto()).isTrue();
        assertThat(c.filas()).extracting(ComprobanteResponse.Fila::etiqueta).endsWith("Cuenta de cargo", "Código de rechazo");
        assertThat(c.filas()).last().extracting(ComprobanteResponse.Fila::valor).isEqualTo("-1");
        assertThat(c.html()).isEqualTo(EnvioCorreo.comprobanteHtml(t)).contains("Información del producto");
        assertThat(c.nombreArchivo()).isEqualTo("comprobante-UPC123.html");
    }

    @Test
    @DisplayName("Una transacción de otro cliente (o inexistente) responde 404")
    void ajenaNoSeEntrega() {
        TransaccionRepository repo = mock(TransaccionRepository.class);
        when(repo.findByIdAndCuenta_Cliente_Id(7, 1)).thenReturn(Optional.empty());
        ComprobanteService servicio = new ComprobanteService(repo, mock(TicketPago.class));

        ApiResponse<ComprobanteResponse> res = servicio.comprobante(1, 7);

        assertThat(res.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(res.getDatos()).isNull();
    }
}
