package com.proyecto.servicios.service;

import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.CatalogosResponse;

import java.util.List;

/** Catalogos del registro (datos personales) y de domicilios de cualquier pais. */
public interface CatalogoService {

    ApiResponse<CatalogosResponse.Personales> personales();

    ApiResponse<List<CatalogosResponse.Pais>> paises();

    ApiResponse<List<String>> estados(String codigoPais);

    ApiResponse<List<String>> ciudades(String codigoPais, String estado);

    ApiResponse<CatalogosResponse.CodigoPostal> codigoPostal(String codigoPais, String codigoPostal);
}
