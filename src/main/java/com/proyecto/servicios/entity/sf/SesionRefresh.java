package com.proyecto.servicios.entity.sf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Token de renovacion de sesion: se guarda su hash, es de un solo uso y rota en cada renovacion. */
@Entity
@Table(name = "sesiones_refresh")
@Getter
@Setter
@NoArgsConstructor
public class SesionRefresh {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "familia", nullable = false, length = 36)
    private String familia;

    @Column(name = "cliente_id", nullable = false)
    private Integer clienteId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "usado", nullable = false)
    private boolean usado;

    @Column(name = "revocado", nullable = false)
    private boolean revocado;

    @Column(name = "expira", nullable = false)
    private LocalDateTime expira;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
}
