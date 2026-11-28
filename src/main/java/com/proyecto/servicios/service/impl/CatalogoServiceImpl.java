package com.proyecto.servicios.service.impl;

import com.proyecto.servicios.client.DireccionesClient;
import com.proyecto.servicios.client.DireccionesClient.CodigoPostalExterno;
import com.proyecto.servicios.client.DireccionesClient.PaisExterno;
import com.proyecto.servicios.dto.response.ApiResponse;
import com.proyecto.servicios.dto.response.CatalogosResponse.CodigoPostal;
import com.proyecto.servicios.dto.response.CatalogosResponse.Opcion;
import com.proyecto.servicios.dto.response.CatalogosResponse.Pais;
import com.proyecto.servicios.dto.response.CatalogosResponse.Personales;
import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.validation.ValidacionPatrones;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.text.Collator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Catalogos del registro. Los datos personales son fijos; los geograficos vienen de {@link DireccionesClient}
 * y se guardan en memoria un dia para no consultar la API externa en cada pantalla. Si la API externa no
 * responde, se devuelve 503 y las apps permiten escribir el domicilio a mano.
 */
@Service
@Slf4j
public class CatalogoServiceImpl implements CatalogoService {

    static final String MSG_SIN_SERVICIO =
            "El catálogo de direcciones no está disponible en este momento. Escriba los datos a mano.";
    static final String MSG_PAIS = "El país no es válido.";
    static final String MSG_CP_NO_ENCONTRADO = "No encontramos ese código postal. Revise el número o escriba la dirección a mano.";
    private static final Duration VIGENCIA = Duration.ofHours(24);
    private static final Locale ESPANOL = Locale.forLanguageTag("es-MX");

    private static final Personales PERSONALES = new Personales(
            List.of(new Opcion("M", "Masculino"), new Opcion("F", "Femenino"), new Opcion("O", "Otro")),
            List.of(new Opcion("SOLTERO", "Soltero(a)"), new Opcion("CASADO", "Casado(a)"),
                    new Opcion("DIVORCIADO", "Divorciado(a)"), new Opcion("VIUDO", "Viudo(a)"),
                    new Opcion("UNION_LIBRE", "Unión libre")),
            List.of("Mexicana", "Estadounidense", "Canadiense", "Guatemalteca", "Salvadoreña", "Hondureña", "Nicaragüense",
                    "Costarricense", "Panameña", "Cubana", "Dominicana", "Puertorriqueña", "Venezolana", "Colombiana",
                    "Ecuatoriana", "Peruana", "Boliviana", "Chilena", "Argentina", "Uruguaya", "Paraguaya", "Brasileña",
                    "Española", "Francesa", "Alemana", "Italiana", "Portuguesa", "Británica", "China", "Japonesa",
                    "Coreana", "India", "Otra"),
            List.of("Empleado(a)", "Estudiante", "Comerciante", "Profesionista independiente", "Empresario(a)",
                    "Servidor(a) público(a)", "Docente", "Médico(a) o personal de salud", "Ingeniero(a)",
                    "Desarrollador(a) de software", "Contador(a)", "Abogado(a)", "Técnico(a)", "Obrero(a)",
                    "Agricultor(a)", "Transportista", "Hogar", "Jubilado(a) o pensionado(a)", "Desempleado(a)", "Otra"),
            rangosIngreso());

    /** De $0 a $100,000 en tramos de $10,000 y uno final; el valor es el tope del rango. */
    static List<Opcion> rangosIngreso() {
        java.text.NumberFormat pesos = java.text.NumberFormat.getIntegerInstance(ESPANOL);
        java.util.List<Opcion> rangos = new java.util.ArrayList<>();
        for (java.math.BigDecimal tope : com.proyecto.servicios.validation.RangosIngreso.TOPES) {
            java.math.BigDecimal minimo = com.proyecto.servicios.validation.RangosIngreso.minimo(tope);
            String texto = tope.compareTo(com.proyecto.servicios.validation.RangosIngreso.TOPE_ABIERTO) == 0
                    ? "Más de $100,000"
                    : "$" + pesos.format(minimo) + " a $" + pesos.format(tope);
            rangos.add(new Opcion(tope.toPlainString(), texto));
        }
        return List.copyOf(rangos);
    }

    private record Entrada(Object valor, Instant expira) {
    }

    private final DireccionesClient cliente;
    private final com.proyecto.servicios.repository.sf.CodigoPostalMxRepository codigosMx;
    private final com.proyecto.servicios.repository.sf.NacionalidadRepository nacionalidades;
    private final Clock clock;
    private final Map<String, Entrada> cache = new ConcurrentHashMap<>();

    public CatalogoServiceImpl(DireccionesClient cliente,
                               com.proyecto.servicios.repository.sf.CodigoPostalMxRepository codigosMx,
                               com.proyecto.servicios.repository.sf.NacionalidadRepository nacionalidades, Clock clock) {
        this.cliente = cliente;
        this.codigosMx = codigosMx;
        this.nacionalidades = nacionalidades;
        this.clock = clock;
    }

    @Override
    public ApiResponse<Personales> personales() {
        List<String> lista = catalogoNacionalidades();
        Personales datos = lista.isEmpty() ? PERSONALES
                : new Personales(PERSONALES.sexos(), PERSONALES.estadosCiviles(), lista, PERSONALES.ocupaciones(),
                PERSONALES.rangosIngreso());
        return ApiResponse.exito(HttpStatus.OK, "Catálogos de datos personales.", datos);
    }

    /** Nacionalidades del catalogo en la base: "Mexicana" primero, las demas en orden alfabetico y "Otra" al final. */
    private List<String> catalogoNacionalidades() {
        List<String> nombres = new java.util.ArrayList<>(nacionalidades.findAll().stream()
                .map(com.proyecto.servicios.entity.sf.Nacionalidad::getNombre)
                .sorted(Collator.getInstance(ESPANOL))
                .toList());
        if (nombres.isEmpty()) {
            return List.of();
        }
        if (nombres.remove("Mexicana")) {
            nombres.add(0, "Mexicana");
        }
        nombres.add("Otra");
        return List.copyOf(nombres);
    }

    @Override
    public ApiResponse<List<Pais>> paises() {
        try {
            List<Pais> lista = listaPaises().stream().map(p -> new Pais(p.iso2(), nombreEnEspanol(p))).toList();
            return ApiResponse.exito(HttpStatus.OK, "Países.", lista);
        } catch (RestClientException ex) {
            return sinServicio("paises", ex);
        }
    }

    @Override
    public ApiResponse<List<String>> estados(String codigoPais) {
        try {
            Optional<PaisExterno> pais = buscarPais(codigoPais);
            if (pais.isEmpty()) {
                return ApiResponse.error(HttpStatus.BAD_REQUEST, MSG_PAIS);
            }
            List<String> lista = enCache("estados:" + pais.get().iso2(), () -> ordenar(cliente.estados(pais.get().nombre())));
            return ApiResponse.exito(HttpStatus.OK, "Estados o provincias.", lista);
        } catch (RestClientException ex) {
            return sinServicio("estados", ex);
        }
    }

    @Override
    public ApiResponse<List<String>> ciudades(String codigoPais, String estado) {
        if (estado == null || estado.isBlank() || estado.length() > 100) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, "El estado no es válido.");
        }
        try {
            Optional<PaisExterno> pais = buscarPais(codigoPais);
            if (pais.isEmpty()) {
                return ApiResponse.error(HttpStatus.BAD_REQUEST, MSG_PAIS);
            }
            String llave = "ciudades:" + pais.get().iso2() + ":" + estado.trim().toLowerCase(Locale.ROOT);
            List<String> lista = enCache(llave, () -> ordenar(cliente.ciudades(pais.get().nombre(), estado.trim())));
            return ApiResponse.exito(HttpStatus.OK, "Ciudades o municipios.", lista);
        } catch (RestClientException ex) {
            return sinServicio("ciudades", ex);
        }
    }

    @Override
    public ApiResponse<CodigoPostal> codigoPostal(String codigoPais, String codigoPostal) {
        if (codigoPostal == null || !codigoPostal.trim().matches(ValidacionPatrones.CODIGO_POSTAL)) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, "El código postal debe tener de 3 a 10 letras o números.");
        }
        if (codigoPais == null || !codigoPais.trim().matches("^[A-Za-z]{2}$")) {
            return ApiResponse.error(HttpStatus.BAD_REQUEST, MSG_PAIS);
        }
        String iso2 = codigoPais.trim().toUpperCase(Locale.ROOT);
        String cp = codigoPostal.trim().toUpperCase(Locale.ROOT);
        // Mexico: estado y municipio del catalogo oficial SEPOMEX; las colonias de la API externa, que trae tambien
        // las localidades rurales (SEPOMEX a veces solo tiene la urbana). Si la API externa falla, las de SEPOMEX.
        if ("MX".equals(iso2)) {
            List<com.proyecto.servicios.entity.sf.CodigoPostalMx> filas = codigosMx.findByCodigoPostalOrderByAsentamientoAsc(cp);
            if (!filas.isEmpty()) {
                com.proyecto.servicios.entity.sf.CodigoPostalMx primera = filas.get(0);
                List<String> colonias;
                try {
                    colonias = enCache("cp:" + iso2 + ":" + cp, () -> cliente.codigoPostal(iso2, cp))
                            .map(CodigoPostalExterno::lugares)
                            .filter(l -> !l.isEmpty())
                            .orElse(List.of());
                } catch (RestClientException ex) {
                    colonias = List.of();
                }
                if (colonias.isEmpty()) {
                    colonias = filas.stream().map(com.proyecto.servicios.entity.sf.CodigoPostalMx::getAsentamiento).toList();
                }
                return ApiResponse.exito(HttpStatus.OK, "Código postal encontrado.",
                        new CodigoPostal(iso2, cp, primera.getEstado(), primera.getMunicipio(), primera.getCiudad(), ordenar(colonias)));
            }
        }
        try {
            Optional<CodigoPostalExterno> datos = enCache("cp:" + iso2 + ":" + cp, () -> cliente.codigoPostal(iso2, cp));
            return datos
                    .map(d -> ApiResponse.exito(HttpStatus.OK, "Código postal encontrado.",
                            new CodigoPostal(iso2, cp, d.estado(), ordenar(d.lugares()))))
                    .orElseGet(() -> ApiResponse.error(HttpStatus.NOT_FOUND, MSG_CP_NO_ENCONTRADO));
        } catch (RestClientException ex) {
            return sinServicio("codigo postal", ex);
        }
    }

    private List<PaisExterno> listaPaises() {
        return enCache("paises", () -> cliente.paises().stream()
                .sorted(Comparator.comparing(CatalogoServiceImpl::nombreEnEspanol, Collator.getInstance(ESPANOL)))
                .toList());
    }

    private Optional<PaisExterno> buscarPais(String codigoPais) {
        if (codigoPais == null || !codigoPais.trim().matches("^[A-Za-z]{2}$")) {
            return Optional.empty();
        }
        String iso2 = codigoPais.trim().toUpperCase(Locale.ROOT);
        return listaPaises().stream().filter(p -> p.iso2().equals(iso2)).findFirst();
    }

    /** Nombre del pais en espanol (p. ej. "México"); si Java no lo conoce, el de la API externa. */
    static String nombreEnEspanol(PaisExterno pais) {
        try {
            String nombre = new Locale.Builder().setRegion(pais.iso2()).build().getDisplayCountry(ESPANOL);
            return nombre.isBlank() || nombre.equalsIgnoreCase(pais.iso2()) ? pais.nombre() : nombre;
        } catch (java.util.IllformedLocaleException ex) {
            return pais.nombre();
        }
    }

    private static List<String> ordenar(List<String> lista) {
        return lista.stream().distinct().sorted(Collator.getInstance(ESPANOL)).toList();
    }

    @SuppressWarnings("unchecked")
    private <T> T enCache(String llave, Supplier<T> cargar) {
        Instant ahora = clock.instant();
        Entrada entrada = cache.get(llave);
        if (entrada != null && entrada.expira().isAfter(ahora)) {
            return (T) entrada.valor();
        }
        T valor = cargar.get();
        cache.put(llave, new Entrada(valor, ahora.plus(VIGENCIA)));
        return valor;
    }

    private static <T> ApiResponse<T> sinServicio(String que, RestClientException ex) {
        log.warn("Catalogo de direcciones ({}) no disponible: {}", que, ex.getClass().getSimpleName());
        return ApiResponse.error(HttpStatus.SERVICE_UNAVAILABLE, MSG_SIN_SERVICIO);
    }
}
