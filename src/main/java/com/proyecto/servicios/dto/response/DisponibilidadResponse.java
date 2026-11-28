package com.proyecto.servicios.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** Si un dato unico del registro (correo, usuario, CURP o RFC) todavia esta libre. */
@Schema(description = "Disponibilidad de un dato único del registro")
public record DisponibilidadResponse(@Schema(example = "correo") String campo, @Schema(example = "false") boolean disponible) {
}
