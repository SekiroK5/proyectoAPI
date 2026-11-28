package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.dto.request.CuentaBusquedaRequest;
import com.proyecto.servicios.dto.request.CuentaConsultaRequest;
import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.CuentaResponse;
import com.proyecto.servicios.dto.response.PaginaResponse;
import com.proyecto.servicios.mapper.ClienteMapper;
import com.proyecto.servicios.repository.sf.CuentaRepository;
import com.proyecto.servicios.service.CuentaService;
import com.proyecto.servicios.specification.CuentaSpecification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class CuentaServiceImpl implements CuentaService {

    private static final Sort ORDEN = Sort.by("id");

    private final CuentaRepository cuentaRepository;

    private final RegistroDepositos registroDepositos;

    public CuentaServiceImpl(CuentaRepository cuentaRepository, RegistroDepositos registroDepositos) {
        this.cuentaRepository = cuentaRepository;
        this.registroDepositos = registroDepositos;
    }

    /** Agrega lo depositado este mes y lo que aun puede depositar (limite: ingreso mensual declarado). */
    private CuentaResponse conLimiteDelMes(com.proyecto.servicios.entity.sf.Cuenta cuenta) {
        CuentaResponse res = ClienteMapper.aResponse(cuenta);
        if (res.getLimiteDeposito() != null) {
            java.math.BigDecimal depositado = registroDepositos.depositadoEnElMes(cuenta.getId());
            depositado = depositado == null ? java.math.BigDecimal.ZERO : depositado;
            res.setDepositadoEnElMes(depositado);
            res.setDisponibleParaDepositar(res.getLimiteDeposito().subtract(depositado).max(java.math.BigDecimal.ZERO));
        }
        return res;
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<CuentaResponse> consultar(Integer clienteId, CuentaConsultaRequest request) {
        // Solo la cuenta propia: una ajena se responde igual que una inexistente para no revelar cuales existen
        return cuentaRepository.findByNumeroCuenta(request.getNumeroCuenta())
                .filter(c -> c.getCliente() != null && c.getCliente().getId().equals(clienteId))
                .map(c -> ApiResponse.exito(HttpStatus.OK, "Cuenta encontrada.", conLimiteDelMes(c)))
                .orElseGet(() -> ApiResponse.error(HttpStatus.NOT_FOUND,
                        "No existe una cuenta con el número " + request.getNumeroCuenta() + "."));
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<PaginaResponse<CuentaResponse>> buscar(CuentaBusquedaRequest filtro) {
        PaginaResponse<CuentaResponse> pagina = PaginaResponse.of(
                cuentaRepository.findAll(CuentaSpecification.desde(filtro), filtro.toPageable(ORDEN)),
                ClienteMapper::aResponse);
        String mensaje = pagina.getTotalElementos() == 0
                ? "No se encontraron cuentas con los criterios proporcionados."
                : "Se encontraron " + pagina.getTotalElementos() + " cuenta(s).";
        return ApiResponse.exito(HttpStatus.OK, mensaje, pagina);
    }
}
