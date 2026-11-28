package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.entity.sf.SesionRefresh;
import com.proyecto.servicios.repository.sf.SesionRefreshRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Tokens de renovacion rotatorios (refresh tokens):
 * <ul>
 *   <li>Son 256 bits aleatorios; en la base de datos solo se guarda su hash SHA-256.</li>
 *   <li>Cada uno sirve una sola vez: al renovar se marca como usado y se entrega otro de la misma familia.</li>
 *   <li>Si se presenta uno ya usado (alguien lo copio), se revoca toda la familia y hay que iniciar sesion de nuevo.</li>
 *   <li>Cerrar sesion revoca la familia.</li>
 * </ul>
 */
@Component
@Slf4j
public class TokensRenovacion {

    /** Resultado de una renovacion valida. */
    public record Renovacion(Integer clienteId, String familia, String token) {
    }

    private final SesionRefreshRepository repository;
    private final Clock clock;
    private final Duration vigencia;
    private final SecureRandom aleatorio = new SecureRandom();

    public TokensRenovacion(SesionRefreshRepository repository, Clock clock,
                            @Value("${seguridad.refresh.expiracion-horas:8}") long horas) {
        this.repository = repository;
        this.clock = clock;
        this.vigencia = Duration.ofHours(horas);
    }

    public long segundosVigencia() {
        return vigencia.toSeconds();
    }

    /** Emite un token nuevo de la familia (sesion) indicada. */
    public String emitir(Integer clienteId, String familia) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        SesionRefresh sesion = new SesionRefresh();
        sesion.setFamilia(familia);
        sesion.setClienteId(clienteId);
        sesion.setTokenHash(hash(token));
        LocalDateTime ahora = LocalDateTime.now(clock);
        sesion.setFechaCreacion(ahora);
        sesion.setExpira(ahora.plus(vigencia));
        repository.save(sesion);
        return token;
    }

    /** Consume el token y entrega uno nuevo; vacio si no existe, vencio, fue revocado o ya se habia usado. */
    public Optional<Renovacion> rotar(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return Optional.empty();
        }
        Optional<SesionRefresh> encontrado = repository.findByTokenHash(hash(token));
        if (encontrado.isEmpty()) {
            return Optional.empty();
        }
        SesionRefresh sesion = encontrado.get();
        if (sesion.isRevocado() || LocalDateTime.now(clock).isAfter(sesion.getExpira())) {
            return Optional.empty();
        }
        if (sesion.isUsado() || repository.marcarUsado(sesion.getId()) == 0) {
            // Reutilizacion de un token ya usado: se corta toda la sesion
            log.warn("Token de renovacion reutilizado para cliente ID={}; se revoca la sesion", sesion.getClienteId());
            repository.revocarFamilia(sesion.getFamilia());
            return Optional.empty();
        }
        return Optional.of(new Renovacion(sesion.getClienteId(), sesion.getFamilia(), emitir(sesion.getClienteId(), sesion.getFamilia())));
    }

    public void revocarFamilia(String familia) {
        if (familia != null && !familia.isBlank()) {
            repository.revocarFamilia(familia);
        }
    }

    @Scheduled(cron = "${seguridad.sesiones.limpieza-cron:0 30 3 * * *}")
    public void limpiarVencidos() {
        int borrados = repository.borrarVencidos(LocalDateTime.now(clock));
        if (borrados > 0) {
            log.info("Se eliminaron {} tokens de renovacion vencidos", borrados);
        }
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
