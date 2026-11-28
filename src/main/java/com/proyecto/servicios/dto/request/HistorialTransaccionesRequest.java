package com.proyecto.servicios.dto.request;

import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Historial de pagos del usuario de la sesion, paginado y del mas reciente al mas antiguo.
 */
@Getter
@Setter
@NoArgsConstructor
public class HistorialTransaccionesRequest extends PaginacionRequest {

    @Schema(description = "Opcional: solo transacciones con este estatus", example = "APLICADA")
    private EstatusTransaccion estatus;

    @Schema(description = "Opcional: desde esta fecha (AAAA-MM-DD, inclusive). Debe ser una fecha real.", example = "2026-11-01")
    private LocalDate desde;

    @Schema(description = "Opcional: hasta esta fecha (AAAA-MM-DD, inclusive). Debe ser igual o posterior a 'desde'.", example = "2026-11-30")
    private LocalDate hasta;

    @JsonIgnore
    @AssertTrue(message = "La fecha 'hasta' debe ser igual o posterior a 'desde'.")
    public boolean isRangoValido() {
        return desde == null || hasta == null || !hasta.isBefore(desde);
    }
}
