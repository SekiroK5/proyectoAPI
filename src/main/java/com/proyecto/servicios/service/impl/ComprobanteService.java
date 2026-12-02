package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.ComprobanteResponse;
import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.repository.sf.TransaccionRepository;
import com.proyecto.servicios.seguridad.EnvioCorreo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comprobante de un pago propio: el mismo ticket del correo (datos y HTML) para mostrarlo en la app y descargarlo.
 */
@Service
public class ComprobanteService {

    static final String MSG_NO_ENCONTRADA = "No se encontró la transacción.";

    private final TransaccionRepository transaccionRepository;
    private final TicketPago ticketPago;

    public ComprobanteService(TransaccionRepository transaccionRepository, TicketPago ticketPago) {
        this.transaccionRepository = transaccionRepository;
        this.ticketPago = ticketPago;
    }

    /** codigo 1 (404) si la transaccion no existe o no es del cliente. */
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<ComprobanteResponse> comprobante(Integer clienteId, Integer idTransaccion) {
        return transaccionRepository.findByIdAndCuenta_Cliente_Id(idTransaccion, clienteId)
                .map(tx -> ApiResponse.exito(HttpStatus.OK, "Comprobante de la operación.", aRespuesta(ticketPago.ticket(tx))))
                .orElseGet(() -> ApiResponse.error(HttpStatus.NOT_FOUND, MSG_NO_ENCONTRADA));
    }

    static ComprobanteResponse aRespuesta(TicketPago.Ticket t) {
        return new ComprobanteResponse(
                EnvioCorreo.tituloComprobante(t.estatus()),
                t.estatus(),
                t.monto(),
                EnvioCorreo.importe(t.monto()),
                t.servicio(),
                t.producto(),
                EnvioCorreo.fechaComprobante(t.fecha()),
                t.motivo(),
                t.estatus() == EstatusTransaccion.RECHAZADA,
                EnvioCorreo.filasComprobante(t).stream().map(f -> new ComprobanteResponse.Fila(f[0], f[1])).toList(),
                t.leyenda(),
                t.upc(),
                EnvioCorreo.comprobanteHtml(t),
                "comprobante-" + t.upc() + ".html");
    }
}
