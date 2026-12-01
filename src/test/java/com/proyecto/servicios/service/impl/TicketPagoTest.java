package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.entity.sf.Cliente;
import com.proyecto.servicios.entity.sf.Cuenta;
import com.proyecto.servicios.entity.sf.Transaccion;
import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.model.producto.ProductoDto;
import com.proyecto.servicios.seguridad.EnvioCorreo;
import com.proyecto.servicios.service.ProductoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketPagoTest {

    @Mock
    private EnvioCorreo envioCorreo;
    @Mock
    private ProductoService productoService;

    private TicketPago ticketPago;

    @BeforeEach
    void setUp() {
        // Executor sincrono: el correo "sale" en el mismo hilo para poder verificarlo
        ticketPago = new TicketPago(envioCorreo, productoService, Runnable::run);
    }

    private static Transaccion transaccion(EstatusTransaccion estatus, String codigo) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Juan");
        cliente.setCorreoElectronico("juan.perez@correo.com");
        Cuenta cuenta = new Cuenta();
        cuenta.setCliente(cliente);
        cuenta.setNumeroCuenta("1234567890123456");
        Transaccion tx = new Transaccion();
        tx.setCuenta(cuenta);
        tx.setIdServicio(133);
        tx.setIdProducto(582);
        tx.setMonto(new BigDecimal("150.00"));
        tx.setUpc("UPC123");
        tx.setReferencia("25720381");
        tx.setTelefono("1111111111");
        tx.setNumAutorizacion("-1");
        tx.setEstatus(estatus);
        tx.setCodigoRespuesta(codigo);
        tx.setPin("PIN-SECRETO");
        tx.setFechaCreacion(LocalDateTime.of(2026, 11, 27, 18, 30));
        return tx;
    }

    private void conProducto(String leyenda) {
        ProductoDto p = new ProductoDto();
        p.setIdServicio(133);
        p.setIdProducto(582);
        p.setServicio("CFE");
        p.setProducto("Pago de luz");
        p.setLegend(leyenda);
        when(productoService.obtenerProductos()).thenReturn(List.of(p));
    }

    @Test
    @DisplayName("Pago rechazado: el ticket lleva la leyenda del producto, el motivo y no muestra el PIN")
    void rechazado_conLeyenda() {
        conProducto("  Conserve este ticket para aclaraciones.  ");

        ticketPago.programar(transaccion(EstatusTransaccion.RECHAZADA, "70"));

        ArgumentCaptor<TicketPago.Ticket> captor = ArgumentCaptor.forClass(TicketPago.Ticket.class);
        verify(envioCorreo).enviarTicket(captor.capture());
        TicketPago.Ticket t = captor.getValue();
        assertThat(t.destino()).isEqualTo("juan.perez@correo.com");
        assertThat(t.servicio()).isEqualTo("CFE");
        assertThat(t.leyenda()).isEqualTo("Conserve este ticket para aclaraciones.");
        // El codigo va en su propio renglon, no en el mensaje rojo de arriba
        assertThat(t.motivo()).isNotBlank().doesNotContain("Código", "-1", "70", "GP-");
        assertThat(t.codigoRechazo()).isEqualTo("-1");
        assertThat(t.pin()).isNull();
        assertThat(t.folio()).isNull();
        assertThat(t.telefono()).isNull();
    }

    @Test
    @DisplayName("Pago que nunca llegó a GestoPago: motivo de sin conexión")
    void rechazado_sinConexion() {
        assertThat(TicketPago.motivo(transaccion(EstatusTransaccion.RECHAZADA, null))).isEqualTo(TicketPago.MOTIVO_SIN_CONEXION);
        assertThat(TicketPago.motivo(transaccion(EstatusTransaccion.PENDIENTE_CONFIRMACION, null))).isEqualTo(TicketPago.MOTIVO_EN_PROCESO);
        assertThat(TicketPago.motivo(transaccion(EstatusTransaccion.APLICADA, "01"))).isNull();
    }

    @Test
    @DisplayName("Pago exitoso: incluye el PIN; sin catálogo el ticket sale igual, sin leyenda")
    void exitoso_sinCatalogo() {
        when(productoService.obtenerProductos()).thenThrow(new IllegalStateException("sin catalogo"));

        TicketPago.Ticket t = ticketPago.armar(transaccion(EstatusTransaccion.APLICADA, "01"));

        assertThat(t.pin()).isEqualTo("PIN-SECRETO");
        assertThat(t.servicio()).isEqualTo("Servicio 133");
        assertThat(t.leyenda()).isNull();
    }
}
