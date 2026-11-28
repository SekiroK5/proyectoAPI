package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.dto.request.ClienteBusquedaRequest;
import com.proyecto.servicios.dto.request.ClienteConsultaRequest;
import com.proyecto.servicios.dto.request.ClienteCreateRequest;
import com.proyecto.servicios.dto.request.ClienteEliminacionRequest;
import com.proyecto.servicios.dto.request.ClienteLlaveRequest;
import com.proyecto.servicios.dto.request.ClienteUpdateRequest;
import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.ClienteResponse;
import com.proyecto.servicios.dto.response.PaginaResponse;
import com.proyecto.servicios.entity.sf.Cliente;
import com.proyecto.servicios.entity.sf.Cuenta;
import com.proyecto.servicios.enums.Catalogos.EstatusCuenta;
import com.proyecto.servicios.mapper.ClienteMapper;
import com.proyecto.servicios.repository.sf.ClienteRepository;
import com.proyecto.servicios.repository.sf.CuentaRepository;
import com.proyecto.servicios.seguridad.VerificacionCorreo;
import com.proyecto.servicios.service.ClienteService;
import com.proyecto.servicios.specification.ClienteSpecification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.Optional;

@Service
@Slf4j
public class ClienteServiceImpl implements ClienteService {

    static final String MSG_NO_ENCONTRADO = "No existe un cliente con el nombre y correo electrónico proporcionados.";
    static final String MSG_CORREO_DUPLICADO = "El correo ya se encuentra registrado. Intente con otro correo.";
    static final String MSG_CURP_DUPLICADA = "Ya existe un cliente registrado con la CURP proporcionada.";
    static final String MSG_RFC_DUPLICADO = "Ya existe un cliente registrado con el RFC proporcionado.";
    static final String MSG_USUARIO_DUPLICADO = "El nombre de usuario ya se encuentra registrado. Intente con otro.";

    private static final int MAX_INTENTOS_NUMERO_CUENTA = 10;
    private static final Sort ORDEN = Sort.by("id");

    private final ClienteRepository clienteRepository;
    private final CuentaRepository cuentaRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificacionCorreo verificacionCorreo;
    private final com.proyecto.servicios.seguridad.TokenJwt tokenJwt;
    private final com.proyecto.servicios.seguridad.ValidadorDominioCorreo validadorDominio;
    private final BigDecimal saldoInicial;
    private final SecureRandom random = new SecureRandom();

    public ClienteServiceImpl(ClienteRepository clienteRepository,
                              CuentaRepository cuentaRepository,
                              PasswordEncoder passwordEncoder,
                              VerificacionCorreo verificacionCorreo,
                              com.proyecto.servicios.seguridad.TokenJwt tokenJwt,
                              com.proyecto.servicios.seguridad.ValidadorDominioCorreo validadorDominio,
                              @Value("${onboarding.cuenta.saldo-inicial:0.00}") BigDecimal saldoInicial) {
        this.tokenJwt = tokenJwt;
        this.validadorDominio = validadorDominio;
        // Regla: el saldo inicial lo define el sistema y no puede ser negativo
        if (saldoInicial == null || saldoInicial.signum() < 0) {
            throw new IllegalStateException("La propiedad onboarding.cuenta.saldo-inicial no puede ser negativa");
        }
        this.clienteRepository = clienteRepository;
        this.cuentaRepository = cuentaRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificacionCorreo = verificacionCorreo;
        this.saldoInicial = saldoInicial.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<com.proyecto.servicios.dto.response.DisponibilidadResponse> disponibilidad(String campo, String valor) {
        String texto = valor == null ? "" : valor.trim();
        if (campo == null || texto.isEmpty() || texto.length() > 100) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, "Indique el campo y el valor a revisar.");
        }
        String formato;
        boolean existe;
        switch (campo) {
            case "correo" -> {
                String correo = com.proyecto.servicios.util.Texto.minusculas(texto);
                formato = correo.matches(com.proyecto.servicios.validation.ValidacionPatrones.CORREO)
                        ? validadorDominio.problema(correo)
                        : "El correo electrónico no tiene un formato válido.";
                existe = formato == null && clienteRepository.existsByCorreoElectronico(correo);
            }
            case "usuario" -> {
                String usuario = com.proyecto.servicios.util.Texto.minusculas(texto);
                formato = usuario.matches("^[a-zA-Z0-9._-]{4,50}$") ? null : "El nombre de usuario no tiene un formato válido.";
                existe = formato == null && clienteRepository.existsByNombreUsuario(usuario);
            }
            case "curp" -> {
                String curp = com.proyecto.servicios.util.Texto.mayusculas(texto);
                formato = curp.matches(com.proyecto.servicios.validation.ValidacionPatrones.CURP) ? null : "La CURP no cumple con el formato oficial.";
                existe = formato == null && clienteRepository.existsByCurp(curp);
            }
            case "rfc" -> {
                String rfc = com.proyecto.servicios.util.Texto.mayusculas(texto);
                formato = rfc.matches(com.proyecto.servicios.validation.ValidacionPatrones.RFC) ? null : "El RFC no cumple con el formato oficial.";
                existe = formato == null && clienteRepository.existsByRfc(rfc);
            }
            default -> {
                return ApiResponse.error(HttpStatus.BAD_REQUEST, "El campo debe ser correo, usuario, curp o rfc.");
            }
        }
        if (formato != null) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, formato);
        }
        String mensaje = existe ? MENSAJES_EN_USO.get(campo) : "Disponible.";
        return ApiResponse.exito(HttpStatus.OK, mensaje, new com.proyecto.servicios.dto.response.DisponibilidadResponse(campo, !existe));
    }

    private static final java.util.Map<String, String> MENSAJES_EN_USO = java.util.Map.of(
            "correo", "Este correo electrónico ya está registrado. Use otro o inicie sesión.",
            "usuario", "Este nombre de usuario ya está en uso. Elija otro.",
            "curp", "Ya existe una cuenta con esta CURP.",
            "rfc", "Ya existe una cuenta con este RFC.");

    @Override
    @Transactional("sfTransactionManager")
    public ApiResponse<ClienteResponse> registrar(ClienteCreateRequest request) {
        // La mayoria de edad y los formatos ya los validaron las anotaciones del DTO (@Valid)
        String dominio = validadorDominio.problema(request.getCorreoElectronico());
        if (dominio != null) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, dominio);
        }
        String duplicado = buscarDatoDuplicado(request);
        if (duplicado != null) {
            log.warn("Alta rechazada: {}", duplicado);
            return ApiResponse.error(HttpStatus.CONFLICT, duplicado);
        }

        Cliente cliente = ClienteMapper.aEntidad(request);
        cliente.setActivo(true);
        cliente.setContrasenaHash(passwordEncoder.encode(request.getContrasena()));
        // El correo se confirma con un codigo; si el envio falla se puede pedir otro al iniciar sesion
        boolean correoEnviado = verificacionCorreo.iniciar(cliente);
        Cliente guardado = clienteRepository.save(cliente);

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta(generarNumeroCuentaUnico());
        cuenta.setCliente(guardado);
        cuenta.setSaldo(saldoInicial);
        cuenta.setEstatus(EstatusCuenta.ACTIVA);
        guardado.setCuenta(cuentaRepository.save(cuenta));

        log.info("Cliente registrado ID={}, cuenta={}", guardado.getId(), cuenta.getNumeroCuenta());
        String mensaje = correoEnviado
                ? "Cuenta creada. Le enviamos un código a su correo: escríbalo para confirmarlo."
                : "Cuenta creada. No pudimos enviar el código a su correo; pida otro con \"Reenviar código\".";
        ClienteResponse respuesta = ClienteMapper.aResponse(guardado);
        // Permite confirmar el correo en ese momento, sin iniciar sesion primero
        respuesta.setTokenVerificacionCorreo(tokenJwt.emitirVerificacionCorreo(guardado.getId(), guardado.getNombreUsuario()));
        return ApiResponse.exito(HttpStatus.CREATED, mensaje, respuesta);
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<PaginaResponse<ClienteResponse>> listar() {
        return paginaDeClientes(new ClienteBusquedaRequest());
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<PaginaResponse<ClienteResponse>> buscar(ClienteBusquedaRequest filtro) {
        return paginaDeClientes(filtro);
    }

    /** Busqueda paginada compartida por listar y buscar (corre dentro de la transaccion de quien la llama). */
    private ApiResponse<PaginaResponse<ClienteResponse>> paginaDeClientes(ClienteBusquedaRequest filtro) {
        PaginaResponse<ClienteResponse> pagina = PaginaResponse.of(
                clienteRepository.findAll(ClienteSpecification.desde(filtro), filtro.toPageable(ORDEN)),
                ClienteMapper::aResponse);
        String mensaje = pagina.getTotalElementos() == 0
                ? "No se encontraron clientes con los criterios proporcionados."
                : "Se encontraron " + pagina.getTotalElementos() + " cliente(s).";
        return ApiResponse.exito(HttpStatus.OK, mensaje, pagina);
    }

    @Override
    @Transactional(value = "sfTransactionManager", readOnly = true)
    public ApiResponse<ClienteResponse> consultar(ClienteConsultaRequest request) {
        return localizar(request)
                .map(c -> ApiResponse.exito(HttpStatus.OK, "Cliente encontrado.", ClienteMapper.aResponse(c)))
                .orElseGet(ClienteServiceImpl::noEncontrado);
    }

    @Override
    @Transactional("sfTransactionManager")
    public ApiResponse<ClienteResponse> actualizar(ClienteUpdateRequest request) {
        Optional<Cliente> encontrado = localizar(request);
        if (encontrado.isEmpty()) {
            return noEncontrado();
        }
        Cliente cliente = encontrado.get();

        boolean reactivar = Boolean.TRUE.equals(request.getActivo());
        if (!Boolean.TRUE.equals(cliente.getActivo()) && !reactivar) {
            return ApiResponse.error(HttpStatus.CONFLICT,
                    "El cliente está dado de baja. Para modificarlo primero reactívelo enviando \"activo\": true.");
        }
        String nuevoCorreo = request.getNuevoCorreoElectronico();
        if (nuevoCorreo != null && clienteRepository.existsByCorreoElectronicoAndIdNot(nuevoCorreo, cliente.getId())) {
            return ApiResponse.error(HttpStatus.CONFLICT, MSG_CORREO_DUPLICADO);
        }

        ClienteMapper.aplicarCambios(request, cliente);
        if (request.getActivo() != null) {
            cambiarEstado(cliente, request.getActivo());
        }
        Cliente actualizado = clienteRepository.saveAndFlush(cliente);

        log.info("Cliente ID={} actualizado", actualizado.getId());
        return ApiResponse.exito(HttpStatus.OK, "Cliente actualizado correctamente.", ClienteMapper.aResponse(actualizado));
    }

    @Override
    @Transactional("sfTransactionManager")
    public ApiResponse<ClienteResponse> eliminar(ClienteEliminacionRequest request) {
        Optional<Cliente> encontrado = localizar(request);
        if (encontrado.isEmpty()) {
            return noEncontrado();
        }
        Cliente cliente = encontrado.get();
        if (!Boolean.TRUE.equals(cliente.getActivo())) {
            return ApiResponse.error(HttpStatus.CONFLICT, "El cliente ya se encuentra dado de baja.");
        }

        cambiarEstado(cliente, false);
        Cliente actualizado = clienteRepository.saveAndFlush(cliente);

        log.info("Cliente ID={} dado de baja (eliminacion logica)", actualizado.getId());
        return ApiResponse.exito(HttpStatus.OK, "Cliente eliminado correctamente (baja lógica).", ClienteMapper.aResponse(actualizado));
    }

    /**
     * Localiza al cliente con la llave compuesta. Acepta cualquier subtipo de ClienteLlaveRequest
     * (consulta, actualizacion o eliminacion).
     */
    private Optional<Cliente> localizar(ClienteLlaveRequest llave) {
        return clienteRepository.findByNombreIgnoreCaseAndCorreoElectronico(llave.getNombre(), llave.getCorreoElectronico());
    }

    private static ApiResponse<ClienteResponse> noEncontrado() {
        return ApiResponse.error(HttpStatus.NOT_FOUND, MSG_NO_ENCONTRADO);
    }

    /** Regla: solo los clientes activos pueden tener cuentas activas. */
    private void cambiarEstado(Cliente cliente, boolean activo) {
        cliente.setActivo(activo);
        if (cliente.getCuenta() != null) {
            cliente.getCuenta().setEstatus(activo ? EstatusCuenta.ACTIVA : EstatusCuenta.INACTIVA);
        }
    }

    /** Devuelve el motivo si CURP, RFC, correo o usuario ya existen; null si todos son unicos. */
    private String buscarDatoDuplicado(ClienteCreateRequest request) {
        if (clienteRepository.existsByCurp(request.getCurp())) {
            return MSG_CURP_DUPLICADA;
        }
        if (clienteRepository.existsByRfc(request.getRfc())) {
            return MSG_RFC_DUPLICADO;
        }
        if (clienteRepository.existsByCorreoElectronico(request.getCorreoElectronico())) {
            return MSG_CORREO_DUPLICADO;
        }
        if (clienteRepository.existsByNombreUsuario(request.getNombreUsuario())) {
            return MSG_USUARIO_DUPLICADO;
        }
        return null;
    }

    /**
     * Genera un numero de cuenta de 16 digitos verificando que no exista.
     * La restriccion UNIQUE en base de datos cubre el caso de concurrencia.
     */
    private String generarNumeroCuentaUnico() {
        for (int intento = 0; intento < MAX_INTENTOS_NUMERO_CUENTA; intento++) {
            String numeroCuenta = String.valueOf(1_000_000_000_000_000L + random.nextLong(9_000_000_000_000_000L));
            if (!cuentaRepository.existsByNumeroCuenta(numeroCuenta)) {
                return numeroCuenta;
            }
        }
        throw new IllegalStateException("No fue posible generar un numero de cuenta unico");
    }
}
