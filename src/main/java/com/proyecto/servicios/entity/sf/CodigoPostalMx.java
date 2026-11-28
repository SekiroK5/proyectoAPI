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

/** Asentamiento del catalogo de codigos postales de Correos de Mexico (SEPOMEX). */
@Entity
@Table(name = "codigos_postales_mx")
@Getter
@Setter
@NoArgsConstructor
public class CodigoPostalMx {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "codigo_postal", nullable = false, length = 5)
    private String codigoPostal;

    @Column(name = "asentamiento", nullable = false, length = 150)
    private String asentamiento;

    @Column(name = "tipo_asentamiento", length = 60)
    private String tipoAsentamiento;

    @Column(name = "municipio", nullable = false, length = 150)
    private String municipio;

    @Column(name = "estado", nullable = false, length = 100)
    private String estado;

    @Column(name = "ciudad", length = 150)
    private String ciudad;
}
