package com.proyecto.servicios.entity.sf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Nacionalidad del catalogo (gentilicio en femenino, p. ej. "Mexicana") con el codigo ISO de su pais. */
@Entity
@Table(name = "nacionalidades")
@Getter
@Setter
@NoArgsConstructor
public class Nacionalidad {

    @Id
    private Integer id;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(name = "pais_iso", nullable = false, length = 2)
    private String paisIso;
}
