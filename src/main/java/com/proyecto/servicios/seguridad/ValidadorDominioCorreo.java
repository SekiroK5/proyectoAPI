package com.proyecto.servicios.seguridad;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Revisa que el dominio de un correo exista y pueda recibir correo, consultando el DNS (registros MX y, si no
 * tiene, A/AAAA). Asi se rechazan correos inventados como {@code asdkjh@qwexyz.com}.
 * <p>
 * No usa servicios externos: el DNS responde en milisegundos. Si el DNS no responde (sin red), el correo se
 * acepta para no bloquear el registro; la confirmacion con codigo sigue siendo obligatoria.
 */
@Component
@Slf4j
public class ValidadorDominioCorreo {

    public static final String MSG_DOMINIO = "El dominio del correo no existe o no recibe correos. Revise lo que escribió después de la @.";

    /** Resultado de consultar un dominio en el DNS. */
    enum Resultado { EXISTE, NO_EXISTE, SIN_RESPUESTA }

    /** Consulta DNS reemplazable en las pruebas. */
    interface Resolutor {
        Resultado consultar(String dominio);
    }

    private final boolean activo;
    private final Resolutor resolutor;
    private final Map<String, Resultado> cache = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public ValidadorDominioCorreo(@Value("${seguridad.correo.validar-dominio:true}") boolean activo) {
        this(activo, ValidadorDominioCorreo::consultarDns);
    }

    ValidadorDominioCorreo(boolean activo, Resolutor resolutor) {
        this.activo = activo;
        this.resolutor = resolutor;
    }

    /** null si el dominio existe (o no se pudo comprobar); si no, el mensaje para el usuario. */
    public String problema(String correo) {
        if (!activo || correo == null || !correo.contains("@")) {
            return null;
        }
        String dominio = correo.substring(correo.lastIndexOf('@') + 1).trim().toLowerCase(Locale.ROOT);
        if (dominio.isEmpty()) {
            return MSG_DOMINIO;
        }
        Resultado resultado = cache.get(dominio);
        if (resultado == null) {
            resultado = resolutor.consultar(dominio);
            // Solo se guardan respuestas definitivas; un fallo del DNS se vuelve a intentar despues
            if (resultado != Resultado.SIN_RESPUESTA) {
                cache.put(dominio, resultado);
            }
        }
        return resultado == Resultado.NO_EXISTE ? MSG_DOMINIO : null;
    }

    static Resultado consultarDns(String dominio) {
        Hashtable<String, String> entorno = new Hashtable<>();
        entorno.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        entorno.put("com.sun.jndi.dns.timeout.initial", "2000");
        entorno.put("com.sun.jndi.dns.timeout.retries", "1");
        DirContext contexto = null;
        try {
            contexto = new InitialDirContext(entorno);
            Attributes registros = contexto.getAttributes(dominio, new String[]{"MX", "A", "AAAA"});
            for (String tipo : new String[]{"MX", "A", "AAAA"}) {
                Attribute atributo = registros.get(tipo);
                if (atributo != null && atributo.size() > 0) {
                    return Resultado.EXISTE;
                }
            }
            return Resultado.NO_EXISTE;
        } catch (NameNotFoundException e) {
            return Resultado.NO_EXISTE;
        } catch (NamingException e) {
            log.warn("No se pudo consultar el DNS del dominio {}: {}", dominio, e.getClass().getSimpleName());
            return Resultado.SIN_RESPUESTA;
        } finally {
            if (contexto != null) {
                try {
                    contexto.close();
                } catch (NamingException ignorada) {
                    // Nada que cerrar
                }
            }
        }
    }
}
