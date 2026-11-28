package com.proyecto.servicios.controller;

import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.CatalogosResponse;
import com.proyecto.servicios.service.CatalogoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Catálogos", description = "Catálogos del registro y direcciones de cualquier país (públicos, sin sesión)")
@RestController
@RequestMapping(value = "/api/v1/catalogos", produces = MediaType.APPLICATION_JSON_VALUE)
@Slf4j
public class CatalogoController {

    private final CatalogoService catalogoService;

    public CatalogoController(CatalogoService catalogoService) {
        this.catalogoService = catalogoService;
    }

    @Operation(summary = "Datos personales", description = "Sexos, estados civiles, nacionalidades y ocupaciones.")
    @GetMapping("/personales")
    public ResponseEntity<ApiResponse<CatalogosResponse.Personales>> personales() {
        return responder(catalogoService.personales());
    }

    @Operation(summary = "Países", description = "Todos los países con su código ISO y nombre en español. 200 o 503.")
    @GetMapping("/paises")
    public ResponseEntity<ApiResponse<List<CatalogosResponse.Pais>>> paises() {
        log.info("GET /api/v1/catalogos/paises");
        return responder(catalogoService.paises());
    }

    @Operation(summary = "Estados o provincias de un país", description = "pais = código ISO de 2 letras. 200, 400 o 503.")
    @GetMapping("/estados")
    public ResponseEntity<ApiResponse<List<String>>> estados(@RequestParam String pais) {
        log.info("GET /api/v1/catalogos/estados?pais={}", pais);
        return responder(catalogoService.estados(pais));
    }

    @Operation(summary = "Ciudades o municipios de un estado", description = "200, 400 o 503.")
    @GetMapping("/ciudades")
    public ResponseEntity<ApiResponse<List<String>>> ciudades(@RequestParam String pais, @RequestParam String estado) {
        log.info("GET /api/v1/catalogos/ciudades?pais={}", pais);
        return responder(catalogoService.ciudades(pais, estado));
    }

    @Operation(summary = "Buscar un código postal", description = "Estado y colonias o ciudades del código postal. 200, 400, 404 o 503.")
    @GetMapping("/codigo-postal")
    public ResponseEntity<ApiResponse<CatalogosResponse.CodigoPostal>> codigoPostal(@RequestParam String pais,
                                                                                      @RequestParam("cp") String codigoPostal) {
        log.info("GET /api/v1/catalogos/codigo-postal?pais={}", pais);
        return responder(catalogoService.codigoPostal(pais, codigoPostal));
    }

    private static <T> ResponseEntity<ApiResponse<T>> responder(ApiResponse<T> respuesta) {
        return ResponseEntity.status(respuesta.getStatus()).body(respuesta);
    }
}
