package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.entity.sf.SesionRefresh;
import com.proyecto.servicios.repository.sf.SesionRefreshRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokensRenovacionTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T18:00:00Z"), ZoneOffset.UTC);

    @Mock
    private SesionRefreshRepository repository;

    private TokensRenovacion tokens;

    @BeforeEach
    void setUp() {
        tokens = new TokensRenovacion(repository, RELOJ, 8);
    }

    private SesionRefresh guardada(String token, boolean usado, boolean revocado, LocalDateTime expira) {
        SesionRefresh s = new SesionRefresh();
        s.setId(1L);
        s.setFamilia("fam-1");
        s.setClienteId(7);
        s.setTokenHash(TokensRenovacion.hash(token));
        s.setUsado(usado);
        s.setRevocado(revocado);
        s.setExpira(expira);
        return s;
    }

    @Test
    @DisplayName("Emitir: guarda solo el hash del token con 8 horas de vigencia")
    void emitir_guardaHash() {
        String token = tokens.emitir(7, "fam-1");

        ArgumentCaptor<SesionRefresh> captor = ArgumentCaptor.forClass(SesionRefresh.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getTokenHash()).isEqualTo(TokensRenovacion.hash(token)).isNotEqualTo(token);
        assertThat(captor.getValue().getExpira()).isEqualTo(LocalDateTime.of(2026, 11, 28, 2, 0));
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);
    }

    @Test
    @DisplayName("Rotar: un token vigente se consume y entrega otro de la misma familia")
    void rotar_valido() {
        when(repository.findByTokenHash(TokensRenovacion.hash("abc"))).thenReturn(
                Optional.of(guardada("abc", false, false, LocalDateTime.of(2026, 11, 28, 0, 0))));
        when(repository.marcarUsado(1L)).thenReturn(1);

        Optional<TokensRenovacion.Renovacion> r = tokens.rotar("abc");

        assertThat(r).isPresent();
        assertThat(r.get().clienteId()).isEqualTo(7);
        assertThat(r.get().familia()).isEqualTo("fam-1");
        assertThat(r.get().token()).isNotEqualTo("abc");
    }

    @Test
    @DisplayName("Rotar un token ya usado: se revoca toda la sesión (posible robo)")
    void rotar_reutilizado() {
        when(repository.findByTokenHash(TokensRenovacion.hash("abc"))).thenReturn(
                Optional.of(guardada("abc", true, false, LocalDateTime.of(2026, 11, 28, 0, 0))));

        assertThat(tokens.rotar("abc")).isEmpty();
        verify(repository).revocarFamilia("fam-1");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Rotar un token vencido, revocado o desconocido: no renueva")
    void rotar_invalido() {
        when(repository.findByTokenHash(TokensRenovacion.hash("vencido"))).thenReturn(
                Optional.of(guardada("vencido", false, false, LocalDateTime.of(2026, 11, 27, 17, 0))));
        when(repository.findByTokenHash(TokensRenovacion.hash("revocado"))).thenReturn(
                Optional.of(guardada("revocado", false, true, LocalDateTime.of(2026, 11, 28, 0, 0))));

        assertThat(tokens.rotar("vencido")).isEmpty();
        assertThat(tokens.rotar("revocado")).isEmpty();
        assertThat(tokens.rotar("nadie")).isEmpty();
        assertThat(tokens.rotar(" ")).isEmpty();
        verify(repository, never()).marcarUsado(any());
    }
}
