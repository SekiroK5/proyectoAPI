package com.proyecto.servicios.dto.response;

import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Comprobante de un pago: el mismo ticket que se manda por correo. Trae sus datos (para dibujarlo en la app)
 * y el HTML del correo (para mostrarlo tal cual o descargarlo).
 */
@Schema(description = "Comprobante de un pago, igual al ticket que se manda por correo")
public record ComprobanteResponse(
        @Schema(example = "Pago rechazado") String titulo,
        @Schema(example = "RECHAZADA") EstatusTransaccion estatus,
        @Schema(example = "450.00") BigDecimal monto,
        @Schema(example = "$450.00") String importe,
        @Schema(example = "CFE") String servicio,
        @Schema(example = "Pago de luz") String producto,
        @Schema(example = "1 de diciembre de 2026, 10:42") String fecha,
        @Schema(description = "Motivo del rechazo o del estado en proceso; null en pagos exitosos") String motivo,
        @Schema(description = "true si el importe se devolvió a la cuenta") boolean importeDevuelto,
        @Schema(description = "Renglones del detalle, en el mismo orden que el correo") List<Fila> filas,
        @Schema(description = "Leyenda del producto (por qué pudo fallar y cómo tratarlo)") String leyenda,
        @Schema(description = "Identificador de la operación (UPC)") String upc,
        @Schema(description = "HTML del comprobante, idéntico al del correo") String html,
        @Schema(example = "comprobante-SXJ0DEJ5SP.html") String nombreArchivo) {

    @Schema(description = "Renglón del detalle del comprobante")
    public record Fila(@Schema(example = "Código de rechazo") String etiqueta, @Schema(example = "-1") String valor) {
    }
}
