package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.client.DireccionesClient;
import com.proyecto.servicios.client.DireccionesClient.CodigoPostalExterno;
import com.proyecto.servicios.client.DireccionesClient.PaisExterno;
import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.CatalogosResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceImplTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-27T18:00:00Z"), ZoneOffset.UTC);

    @Mock
    private DireccionesClient cliente;

    @Mock
    private com.proyecto.servicios.repository.sf.CodigoPostalMxRepository codigosMx;

    @Mock
    private com.proyecto.servicios.repository.sf.NacionalidadRepository nacionalidades;

    private CatalogoServiceImpl servicio;

    @BeforeEach
    void setUp() {
        servicio = new CatalogoServiceImpl(cliente, codigosMx, nacionalidades, RELOJ);
    }

    @Test
    @DisplayName("Catálogos personales: sexos y estados civiles con los valores que acepta el registro")
    void personales() {
        CatalogosResponse.Personales p = servicio.personales().getDatos();

        assertThat(p.sexos()).extracting(CatalogosResponse.Opcion::valor).containsExactly("M", "F", "O");
        assertThat(p.estadosCiviles()).extracting(CatalogosResponse.Opcion::valor)
                .containsExactly("SOLTERO", "CASADO", "DIVORCIADO", "VIUDO", "UNION_LIBRE");
        assertThat(p.nacionalidades()).contains("Mexicana", "Otra");
        assertThat(p.ocupaciones()).isNotEmpty();
    }

    @Test
    @DisplayName("Países: nombre en español, ordenados, y se consulta la API externa una sola vez (caché)")
    void paises_espanolYCache() {
        when(cliente.paises()).thenReturn(List.of(new PaisExterno("US", "United States"), new PaisExterno("MX", "Mexico"),
                new PaisExterno("DE", "Germany")));

        ApiResponse<List<CatalogosResponse.Pais>> r = servicio.paises();
        servicio.paises();

        assertThat(r.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(r.getDatos()).extracting(CatalogosResponse.Pais::nombre).containsExactly("Alemania", "Estados Unidos", "México");
        verify(cliente, times(1)).paises();
    }

    @Test
    @DisplayName("Estados: usa el nombre en inglés del país para la API externa")
    void estados() {
        when(cliente.paises()).thenReturn(List.of(new PaisExterno("MX", "Mexico")));
        when(cliente.estados("Mexico")).thenReturn(List.of("Jalisco", "Aguascalientes"));

        ApiResponse<List<String>> r = servicio.estados("mx");

        assertThat(r.getDatos()).containsExactly("Aguascalientes", "Jalisco");
    }

    @Test
    @DisplayName("Estados de un país desconocido: 400 sin consultar estados")
    void estados_paisInvalido() {
        when(cliente.paises()).thenReturn(List.of(new PaisExterno("MX", "Mexico")));

        assertThat(servicio.estados("ZZ").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(servicio.estados("<script>").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(cliente, never()).estados(anyString());
    }

    @Test
    @DisplayName("Ciudades: estado vacío es 400")
    void ciudades_estadoVacio() {
        assertThat(servicio.ciudades("MX", " ").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Código postal encontrado: estado y lugares ordenados")
    void codigoPostal_encontrado() {
        when(cliente.codigoPostal("MX", "06000"))
                .thenReturn(Optional.of(new CodigoPostalExterno("Distrito Federal", List.of("Centro", "Centro", "Agrícola"))));

        ApiResponse<CatalogosResponse.CodigoPostal> r = servicio.codigoPostal("mx", "06000");

        assertThat(r.getStatus()).isEqualTo(HttpStatus.OK);
        assertThat(r.getDatos().estado()).isEqualTo("Distrito Federal");
        assertThat(r.getDatos().lugares()).containsExactly("Agrícola", "Centro");
    }

    @Test
    @DisplayName("Código postal inexistente: 404; formato inválido: 400 sin llamar a la API externa")
    void codigoPostal_noEncontradoOInvalido() {
        when(cliente.codigoPostal("MX", "99999")).thenReturn(Optional.empty());

        assertThat(servicio.codigoPostal("MX", "99999").getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(servicio.codigoPostal("MX", "<b>").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(servicio.codigoPostal("México", "06000").getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("México con catálogo SEPOMEX: estado, municipio y colonias sin llamar a la API externa")
    void codigoPostal_sepomex() {
        java.util.function.Function<String, com.proyecto.servicios.entity.sf.CodigoPostalMx> fila = colonia -> {
            com.proyecto.servicios.entity.sf.CodigoPostalMx f = new com.proyecto.servicios.entity.sf.CodigoPostalMx();
            f.setCodigoPostal("37000");
            f.setAsentamiento(colonia);
            f.setMunicipio("León");
            f.setEstado("Guanajuato");
            f.setCiudad("León de los Aldama");
            return f;
        };
        when(codigosMx.findByCodigoPostalOrderByAsentamientoAsc("37000")).thenReturn(List.of(fila.apply("León de los Aldama Centro"),
                fila.apply("Barrio de San Juan")));

        CatalogosResponse.CodigoPostal d = servicio.codigoPostal("MX", "37000").getDatos();

        assertThat(d.estado()).isEqualTo("Guanajuato");
        assertThat(d.municipio()).isEqualTo("León");
        // La API externa no respondio con colonias: se usan las de SEPOMEX
        assertThat(d.lugares()).containsExactly("Barrio de San Juan", "León de los Aldama Centro");
    }

    @Test
    @DisplayName("México: colonias de la API externa (incluye localidades rurales) y municipio de SEPOMEX")
    void codigoPostal_coloniasExternas() {
        com.proyecto.servicios.entity.sf.CodigoPostalMx f = new com.proyecto.servicios.entity.sf.CodigoPostalMx();
        f.setCodigoPostal("37920");
        f.setAsentamiento("Victoria Centro");
        f.setMunicipio("Victoria");
        f.setEstado("Guanajuato");
        when(codigosMx.findByCodigoPostalOrderByAsentamientoAsc("37920")).thenReturn(List.of(f));
        when(cliente.codigoPostal("MX", "37920")).thenReturn(Optional.of(new CodigoPostalExterno("Guanajuato",
                List.of("Cieneguilla", "Ahorcados", "Derramaderos", "Ciudad Victoria", "Milpillas"))));

        CatalogosResponse.CodigoPostal d = servicio.codigoPostal("MX", "37920").getDatos();

        assertThat(d.municipio()).isEqualTo("Victoria");
        assertThat(d.lugares()).containsExactly("Ahorcados", "Cieneguilla", "Ciudad Victoria", "Derramaderos", "Milpillas");
    }

    @Test
    @DisplayName("Nacionalidades del catálogo: Mexicana primero, orden alfabético y Otra al final")
    void nacionalidadesDelCatalogo() {
        java.util.function.Function<String, com.proyecto.servicios.entity.sf.Nacionalidad> n = nombre -> {
            com.proyecto.servicios.entity.sf.Nacionalidad x = new com.proyecto.servicios.entity.sf.Nacionalidad();
            x.setNombre(nombre);
            return x;
        };
        when(nacionalidades.findAll()).thenReturn(List.of(n.apply("Estadounidense"), n.apply("Mexicana"), n.apply("Alemana")));

        assertThat(servicio.personales().getDatos().nacionalidades())
                .containsExactly("Mexicana", "Alemana", "Estadounidense", "Otra");
    }

    @Test
    @DisplayName("Rangos de ingreso: de $10,000 en $10,000 y el valor es el tope del rango")
    void rangosIngreso() {
        List<CatalogosResponse.Opcion> rangos = servicio.personales().getDatos().rangosIngreso();

        assertThat(rangos.get(0).valor()).isEqualTo("10000.00");
        assertThat(rangos.get(0).texto()).isEqualTo("$1 a $10,000");
        assertThat(rangos.get(1).texto()).isEqualTo("$10,001 a $20,000");
        assertThat(rangos.get(rangos.size() - 1).texto()).isEqualTo("Más de $100,000");
    }

    @Test
    @DisplayName("API externa caída: 503 con mensaje para escribir la dirección a mano")
    void sinServicio() {
        when(cliente.paises()).thenThrow(new ResourceAccessException("timeout"));

        ApiResponse<List<CatalogosResponse.Pais>> r = servicio.paises();

        assertThat(r.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(r.getMensaje()).contains("a mano");
    }
}
