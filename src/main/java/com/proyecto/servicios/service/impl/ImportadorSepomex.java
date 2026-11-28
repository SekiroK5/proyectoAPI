package com.proyecto.servicios.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Carga, una sola vez, el catalogo oficial de codigos postales de Correos de Mexico (SEPOMEX) en la tabla
 * {@code codigos_postales_mx}. El archivo es el "CPdescarga.txt" que se descarga del sitio de Correos de Mexico
 * (formato texto, separado por "|", en ISO-8859-1). Si la tabla ya tiene datos o el archivo no existe, no hace nada.
 * <p>
 * Columnas usadas: d_codigo, d_asenta, d_tipo_asenta, D_mnpio, d_estado y d_ciudad.
 */
@Component
@Slf4j
public class ImportadorSepomex {

    private static final int LOTE = 2000;

    private final JdbcTemplate jdbc;
    private final Path archivo;

    public ImportadorSepomex(@Qualifier("sfDatasource") DataSource dataSource,
                             @Value("${direcciones.sepomex.archivo:./config/sepomex/CPdescarga.txt}") String archivo) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.archivo = Path.of(archivo);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importarSiHaceFalta() {
        Integer filas = jdbc.queryForObject("SELECT COUNT(*) FROM codigos_postales_mx", Integer.class);
        if (filas != null && filas > 0) {
            log.info("Catalogo SEPOMEX cargado: {} asentamientos", filas);
            return;
        }
        if (!Files.isReadable(archivo)) {
            log.info("Catalogo SEPOMEX sin cargar: no se encontro {}. Los codigos postales se buscan en la API externa.", archivo);
            return;
        }
        try {
            int total = importar(archivo);
            log.info("Catalogo SEPOMEX importado: {} asentamientos", total);
        } catch (IOException | RuntimeException e) {
            log.error("No se pudo importar el catalogo SEPOMEX: {}", e.getMessage());
        }
    }

    int importar(Path origen) throws IOException {
        int total = 0;
        List<Object[]> lote = new ArrayList<>(LOTE);
        try (BufferedReader lector = Files.newBufferedReader(origen, Charset.forName("ISO-8859-1"))) {
            String linea;
            while ((linea = lector.readLine()) != null) {
                Object[] fila = fila(linea);
                if (fila == null) {
                    continue;
                }
                lote.add(fila);
                if (lote.size() == LOTE) {
                    total += guardar(lote);
                }
            }
        }
        return total + guardar(lote);
    }

    /** Convierte una linea del archivo en fila; null para el aviso inicial, el encabezado o lineas incompletas. */
    static Object[] fila(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 6 || !c[0].matches("\\d{5}")) {
            return null;
        }
        return new Object[]{c[0], recortar(c[1], 150), recortar(c[2], 60), recortar(c[3], 150), recortar(c[4], 100),
                c[5].isBlank() ? null : recortar(c[5], 150)};
    }

    private static String recortar(String texto, int maximo) {
        String t = texto.trim();
        return t.length() > maximo ? t.substring(0, maximo) : t;
    }

    private int guardar(List<Object[]> lote) {
        if (lote.isEmpty()) {
            return 0;
        }
        jdbc.batchUpdate("INSERT INTO codigos_postales_mx (codigo_postal, asentamiento, tipo_asentamiento, municipio, estado, ciudad) "
                + "VALUES (?, ?, ?, ?, ?, ?)", lote);
        int n = lote.size();
        lote.clear();
        return n;
    }
}
