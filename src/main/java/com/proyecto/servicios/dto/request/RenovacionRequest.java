package com.proyecto.servicios.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Renovacion de la sesion con el token de renovacion vigente (un solo uso). */
@Getter
@Setter
@NoArgsConstructor
public class RenovacionRequest {

    @Schema(description = "Token de renovación recibido al iniciar sesión o en la renovación anterior")
    @NotBlank(message = "El token de renovación es obligatorio.")
    @Size(max = 100, message = "El token de renovación no es válido.")
    private String tokenRenovacion;
}
