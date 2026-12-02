package com.proyecto.servicios.controller;

import com.proyecto.servicios.dto.request.DetalleTransaccionRequest;
import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.ComprobanteResponse;
import com.proyecto.servicios.service.impl.ComprobanteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Comprobante de un pago: el mismo ticket que se manda por correo, para verlo en la app y descargarlo. */
@Tag(name = "Transacciones")
@RestController
@RequestMapping(value = "/api/v1/transaccion", produces = MediaType.APPLICATION_JSON_VALUE)
@Slf4j
public class ComprobanteController {

    private final ComprobanteService comprobanteService;

    public ComprobanteController(ComprobanteService comprobanteService) {
        this.comprobanteService = comprobanteService;
    }

    @Operation(summary = "Comprobante de un pago",
            description = "Ticket de una transacción propia, idéntico al del correo: datos (servicio, importe, motivo, detalle y "
                    + "leyenda del producto) y su HTML para mostrarlo o descargarlo. Respuestas: 200, 400, 401, 404.")
    @PostMapping(value = "/comprobante", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ComprobanteResponse>> comprobante(@Valid @RequestBody DetalleTransaccionRequest request,
                                                                        @AuthenticationPrincipal Jwt sesion) {
        log.info("POST /api/v1/transaccion/comprobante");
        ApiResponse<ComprobanteResponse> respuesta = comprobanteService.comprobante(Integer.valueOf(sesion.getSubject()), request.getId());
        return ResponseEntity.status(respuesta.getStatus()).body(respuesta);
    }
}
