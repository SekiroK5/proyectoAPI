package com.proyecto.servicios.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Datos geograficos de cualquier pais, de dos APIs publicas y gratuitas (sin llave):
 * <ul>
 *   <li>CountriesNow: paises, estados/provincias y ciudades.</li>
 *   <li>Zippopotam: lugares y estado de un codigo postal (unos 60 paises).</li>
 * </ul>
 * Solo se consulta desde la API; las apps web y movil usan {@code /api/v1/catalogos/**}.
 */
@Component
public class DireccionesClient {

    /** Pais de la API externa: codigo ISO de 2 letras y nombre en ingles (el que espera CountriesNow). */
    public record PaisExterno(String iso2, String nombre) {
    }

    /** Respuesta de un codigo postal: estado y lugares (colonias o ciudades). */
    public record CodigoPostalExterno(String estado, List<String> lugares) {
    }

    private final RestClient paises;
    private final RestClient codigosPostales;

    public DireccionesClient(@Value("${direcciones.paises.url:https://countriesnow.space/api/v0.1}") String urlPaises,
                             @Value("${direcciones.codigos-postales.url:https://api.zippopotam.us}") String urlCodigosPostales,
                             @Value("${direcciones.timeout-ms:8000}") int timeoutMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(timeoutMs);
        fabrica.setReadTimeout(timeoutMs);
        this.paises = RestClient.builder().baseUrl(urlPaises).requestFactory(fabrica).build();
        this.codigosPostales = RestClient.builder().baseUrl(urlCodigosPostales).requestFactory(fabrica).build();
    }

    public List<PaisExterno> paises() {
        JsonNode datos = paises.get().uri("/countries/iso").retrieve().body(JsonNode.class);
        List<PaisExterno> lista = new ArrayList<>();
        for (JsonNode p : arreglo(datos)) {
            String iso2 = p.path("Iso2").asText("");
            String nombre = p.path("name").asText("");
            if (iso2.length() == 2 && !nombre.isBlank()) {
                lista.add(new PaisExterno(iso2.toUpperCase(Locale.ROOT), nombre));
            }
        }
        return lista;
    }

    public List<String> estados(String paisEnIngles) {
        JsonNode datos = paises.get()
                .uri(u -> u.path("/countries/states/q").queryParam("country", paisEnIngles).build())
                .retrieve().body(JsonNode.class);
        List<String> lista = new ArrayList<>();
        for (JsonNode e : datos == null ? List.<JsonNode>of() : iterable(datos.path("data").path("states"))) {
            String nombre = e.path("name").asText("");
            if (!nombre.isBlank()) {
                lista.add(nombre);
            }
        }
        return lista;
    }

    public List<String> ciudades(String paisEnIngles, String estado) {
        JsonNode datos = paises.get()
                .uri(u -> u.path("/countries/state/cities/q").queryParam("country", paisEnIngles).queryParam("state", estado).build())
                .retrieve().body(JsonNode.class);
        List<String> lista = new ArrayList<>();
        for (JsonNode c : arreglo(datos)) {
            if (!c.asText("").isBlank()) {
                lista.add(c.asText());
            }
        }
        return lista;
    }

    /** Vacio si el codigo postal no existe o el pais no esta cubierto. */
    public Optional<CodigoPostalExterno> codigoPostal(String iso2, String codigoPostal) {
        JsonNode datos;
        try {
            datos = codigosPostales.get()
                    .uri("/{pais}/{cp}", iso2.toLowerCase(Locale.ROOT), codigoPostal.trim())
                    .retrieve().body(JsonNode.class);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        }
        if (datos == null || !datos.path("places").isArray() || datos.path("places").isEmpty()) {
            return Optional.empty();
        }
        List<String> lugares = new ArrayList<>();
        String estado = null;
        for (JsonNode lugar : datos.path("places")) {
            String nombre = lugar.path("place name").asText("");
            if (!nombre.isBlank() && !lugares.contains(nombre)) {
                lugares.add(nombre);
            }
            if (estado == null && !lugar.path("state").asText("").isBlank()) {
                estado = lugar.path("state").asText();
            }
        }
        return Optional.of(new CodigoPostalExterno(estado, lugares));
    }

    private static Iterable<JsonNode> arreglo(JsonNode datos) {
        return datos == null ? List.of() : iterable(datos.path("data"));
    }

    private static Iterable<JsonNode> iterable(JsonNode nodo) {
        return nodo.isArray() ? nodo : List.of();
    }
}
