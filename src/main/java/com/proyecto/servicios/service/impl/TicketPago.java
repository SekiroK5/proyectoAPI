package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.entity.sf.Cliente;
import com.proyecto.servicios.entity.sf.Transaccion;
import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.handler.RechazoGestoPago;
import com.proyecto.servicios.model.producto.ProductoDto;
import com.proyecto.servicios.seguridad.EnvioCorreo;
import com.proyecto.servicios.service.ProductoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.Executor;

/**
 * Envia al cliente el ticket de su pago por correo cuando el resultado ya se guardo: exitoso, rechazado
 * (con el motivo y la devolucion del saldo) o en proceso de confirmacion. Incluye la leyenda del producto
 * del catalogo de GestoPago (instrucciones de canje, condiciones o aclaraciones).
 * <p>
 * El correo sale en segundo plano y despues de confirmar la transaccion en la base de datos: si el envio
 * falla, el pago no se ve afectado.
 */
@Component
@Slf4j
public class TicketPago {

    static final String MOTIVO_SIN_CONEXION = "No fue posible conectar con GestoPago; no se realizó ningún cargo.";
    static final String MOTIVO_EN_PROCESO =
            "GestoPago no respondió a tiempo. El importe queda apartado mientras se confirma; te avisaremos con otro correo.";

    /** Datos del ticket ya listos para el correo (sin relaciones perezosas de JPA). */
    public record Ticket(String destino, String nombre, EstatusTransaccion estatus, String servicio, String producto,
                         BigDecimal monto, LocalDateTime fecha, String upc, String folio, String idTx, String referencia,
                         String telefono, String pin, String cuenta, String codigoRechazo, String motivo, String leyenda) {
    }

    private final EnvioCorreo envioCorreo;
    private final ProductoService productoService;
    private final Executor executor;

    public TicketPago(EnvioCorreo envioCorreo, ProductoService productoService,
                      @Qualifier("applicationTaskExecutor") Executor executor) {
        this.envioCorreo = envioCorreo;
        this.productoService = productoService;
        this.executor = executor;
    }

    /** Arma el ticket con la transaccion guardada y lo envia al confirmar la transaccion de la base de datos. */
    public void programar(Transaccion tx) {
        Ticket ticket;
        try {
            ticket = armar(tx);
        } catch (RuntimeException ex) {
            log.warn("No se pudo armar el ticket de la transaccion ID={}: {}", tx.getId(), ex.getClass().getSimpleName());
            return;
        }
        Runnable enviar = () -> executor.execute(() -> {
            try {
                envioCorreo.enviarTicket(ticket);
            } catch (RuntimeException ex) {
                log.warn("No se pudo enviar el ticket de la transaccion UPC={}: {}", ticket.upc(), ex.getClass().getSimpleName());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar.run();
                }
            });
        } else {
            enviar.run();
        }
    }

    /** Ticket de una transaccion (el mismo que se manda por correo), para el comprobante en la app. */
    public Ticket ticket(Transaccion tx) {
        return armar(tx);
    }

    Ticket armar(Transaccion tx) {
        Cliente cliente = tx.getCuenta().getCliente();
        Optional<ProductoDto> producto = buscarProducto(tx);
        String telefono = tx.getTelefono() == null || tx.getTelefono().contains("1111111111") ? null : tx.getTelefono();
        return new Ticket(
                cliente.getCorreoElectronico(),
                cliente.getNombre(),
                tx.getEstatus(),
                producto.map(ProductoDto::getServicio).orElse("Servicio " + tx.getIdServicio()),
                producto.map(ProductoDto::getProducto).orElse("Producto " + tx.getIdProducto()),
                tx.getMonto(),
                tx.getFechaActualizacion() != null ? tx.getFechaActualizacion() : tx.getFechaCreacion(),
                tx.getUpc(),
                valido(tx.getNumAutorizacion()),
                valido(tx.getIdTx()),
                tx.getReferencia(),
                telefono,
                tx.getEstatus() == EstatusTransaccion.APLICADA ? tx.getPin() : null,
                tx.getCuenta().getNumeroCuenta(),
                codigoRechazo(tx),
                motivo(tx),
                producto.map(ProductoDto::getLegend).map(String::trim).filter(l -> !l.isEmpty()).orElse(null));
    }

    private Optional<ProductoDto> buscarProducto(Transaccion tx) {
        try {
            return productoService.obtenerProductos().stream()
                    .filter(p -> tx.getIdServicio().equals(p.getIdServicio()) && tx.getIdProducto().equals(p.getIdProducto()))
                    .findFirst();
        } catch (RuntimeException ex) {
            // Sin catalogo el ticket sale igual, solo sin nombre de producto ni leyenda
            return Optional.empty();
        }
    }

    static String motivo(Transaccion tx) {
        return switch (tx.getEstatus()) {
            case RECHAZADA -> tx.getCodigoRespuesta() == null
                    ? MOTIVO_SIN_CONEXION
                    : RechazoGestoPago.de(tx.getCodigoRespuesta()).mensaje(null);
            case PENDIENTE_CONFIRMACION, PENDIENTE -> MOTIVO_EN_PROCESO;
            default -> null;
        };
    }

    /**
     * Codigo de rechazo del ticket: solo -1 (el numero de autorizacion que GestoPago responde al rechazar). En el
     * correo va como renglon debajo de la cuenta de cargo, no en el mensaje de arriba.
     */
    static String codigoRechazo(Transaccion tx) {
        String autorizacion = tx.getNumAutorizacion() == null ? null : tx.getNumAutorizacion().trim();
        return tx.getEstatus() == EstatusTransaccion.RECHAZADA && RechazoGestoPago.CODIGO_RECHAZO.equals(autorizacion)
                ? RechazoGestoPago.CODIGO_RECHAZO
                : null;
    }

    /** GestoPago usa "-1" y "0" cuando no hay folio. */
    private static String valido(String valor) {
        return valor == null || valor.isBlank() || "-1".equals(valor) || "0".equals(valor) ? null : valor;
    }
}
