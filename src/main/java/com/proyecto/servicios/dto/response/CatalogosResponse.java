package com.proyecto.servicios.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Respuestas de los catalogos usados en el registro y en el domicilio. */
public final class CatalogosResponse {

    private CatalogosResponse() {
    }

    @Schema(description = "Opción de un catálogo: valor que se envía a la API y texto que se muestra")
    public record Opcion(@Schema(example = "SOLTERO") String valor, @Schema(example = "Soltero(a)") String texto) {
    }

    @Schema(description = "Catálogos de datos personales del registro")
    public record Personales(List<Opcion> sexos, List<Opcion> estadosCiviles, List<String> nacionalidades,
                             List<String> ocupaciones,
                             @Schema(description = "Rangos de ingreso mensual: el valor es el tope del rango y limita cada depósito")
                             List<Opcion> rangosIngreso) {
    }

    @Schema(description = "País con su código ISO de 2 letras y su nombre en español")
    public record Pais(@Schema(example = "MX") String codigo, @Schema(example = "México") String nombre) {
    }

    @Schema(description = "Estado, municipio y lugares (colonias o ciudades) de un código postal")
    public record CodigoPostal(@Schema(example = "MX") String pais, @Schema(example = "37000") String codigoPostal,
                               @Schema(example = "Guanajuato") String estado,
                               @Schema(description = "Municipio o alcaldía (solo con el catálogo SEPOMEX)", example = "León") String municipio,
                               @Schema(description = "Ciudad, si el código postal pertenece a una", example = "León de los Aldama") String ciudad,
                               @Schema(description = "Colonias (México) o ciudades (otros países)") List<String> lugares) {

        public CodigoPostal(String pais, String codigoPostal, String estado, List<String> lugares) {
            this(pais, codigoPostal, estado, null, null, lugares);
        }
    }
}
