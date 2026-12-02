package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.enums.Catalogos.EstatusTransaccion;
import com.proyecto.servicios.enums.Catalogos.PropositoCodigo;
import com.proyecto.servicios.service.impl.TicketPago;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

/**
 * Envia los correos de la plataforma (codigos y tickets de pago) en HTML y en texto plano. Hay dos formas:
 * <ul>
 *   <li><b>Brevo</b> (API por HTTPS) si hay {@code BREVO_API_KEY}: funciona en la nube (Railway bloquea SMTP
 *       en sus planes Free, Trial y Hobby). El remitente es {@code MAIL_REMITENTE}, verificado en Brevo.</li>
 *   <li><b>SMTP</b> (por ejemplo Gmail con contrasena de aplicacion) si hay {@code MAIL_USERNAME}.</li>
 * </ul>
 * Sin ninguna de las dos se trabaja en modo desarrollo: el codigo se escribe en la consola de la API.
 */
@Component
@Slf4j
public class EnvioCorreo {

    static final String REMITENTE_NOMBRE = "Cobalto";

    /** Envio por la API de Brevo; reemplazable en las pruebas. */
    interface ClienteBrevo {
        void enviar(String apiKey, Map<String, Object> cuerpo);
    }

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String remitente;
    private final String brevoApiKey;
    private final ClienteBrevo brevo;

    /** Solo SMTP (pruebas y uso local). */
    public EnvioCorreo(ObjectProvider<JavaMailSender> mailSender, String remitente) {
        this(mailSender, remitente, "", (ClienteBrevo) null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public EnvioCorreo(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${correo.remitente:${spring.mail.username:}}") String remitente,
                       @Value("${correo.brevo.api-key:}") String brevoApiKey,
                       @Value("${correo.brevo.url:https://api.brevo.com/v3/smtp/email}") String brevoUrl) {
        this(mailSender, remitente, brevoApiKey, clienteHttp(brevoUrl));
    }

    EnvioCorreo(ObjectProvider<JavaMailSender> mailSender, String remitente, String brevoApiKey, ClienteBrevo brevo) {
        this.mailSender = mailSender;
        this.remitente = remitente == null ? "" : remitente.trim();
        this.brevoApiKey = brevoApiKey == null ? "" : brevoApiKey.trim();
        this.brevo = brevo;
    }

    private static ClienteBrevo clienteHttp(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        org.springframework.http.client.SimpleClientHttpRequestFactory fabrica = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(10_000);
        fabrica.setReadTimeout(15_000);
        org.springframework.web.client.RestClient cliente = org.springframework.web.client.RestClient.builder()
                .baseUrl(url).requestFactory(fabrica).build();
        return (apiKey, cuerpo) -> cliente.post()
                .header("api-key", apiKey)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .toBodilessEntity();
    }

    /** true si se envia por la API de Brevo (hay llave y remitente). */
    boolean usaBrevo() {
        return !brevoApiKey.isEmpty() && !remitente.isEmpty() && brevo != null;
    }

    /** true si hay Brevo o cuenta SMTP configurada; false en modo desarrollo (codigo en consola). */
    public boolean configurado() {
        return usaBrevo() || (!remitente.isEmpty() && mailSender.getIfAvailable() != null);
    }

    /** Envia un correo ya armado por Brevo o por SMTP; true si salio. */
    private boolean enviar(String destino, String nombre, String asunto, String texto, String html) {
        if (usaBrevo()) {
            Map<String, Object> cuerpo = new LinkedHashMap<>();
            cuerpo.put("sender", Map.of("name", REMITENTE_NOMBRE, "email", remitente));
            cuerpo.put("to", List.of(nombre == null || nombre.isBlank() ? Map.of("email", destino) : Map.of("email", destino, "name", nombre)));
            cuerpo.put("subject", asunto);
            cuerpo.put("htmlContent", html);
            cuerpo.put("textContent", texto);
            try {
                brevo.enviar(brevoApiKey, cuerpo);
                return true;
            } catch (org.springframework.web.client.RestClientResponseException ex) {
                log.error("Brevo rechazo el correo a {}: HTTP {}", enmascarar(destino), ex.getStatusCode().value());
                return false;
            } catch (RuntimeException ex) {
                log.error("No se pudo enviar el correo a {} por Brevo: {}", enmascarar(destino), ex.getClass().getSimpleName());
                return false;
            }
        }
        try {
            JavaMailSender sender = mailSender.getObject();
            MimeMessage mensaje = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(remitente, REMITENTE_NOMBRE, StandardCharsets.UTF_8.name()));
            helper.setTo(destino);
            helper.setSubject(asunto);
            helper.setText(texto, html);
            sender.send(mensaje);
            return true;
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.error("No se pudo enviar el correo a {}: {}", enmascarar(destino), ex.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Envia el codigo para el proposito indicado.
     *
     * @return true si el correo se envio (o se mostro en consola en modo desarrollo); false si el SMTP fallo
     */
    public boolean enviarCodigo(String destino, String nombre, String codigo, long minutosVigencia, PropositoCodigo proposito) {
        if (!configurado()) {
            log.warn("[MODO DESARROLLO] Correo sin configurar (MAIL_USERNAME). Codigo {} para {} <{}>: {}",
                    proposito, nombre, enmascarar(destino), codigo);
            return true;
        }
        Plantilla plantilla = Plantilla.de(proposito);
        boolean enviado = enviar(destino, nombre, plantilla.asunto(),
                texto(plantilla, nombre, codigo, minutosVigencia), html(plantilla, nombre, codigo, minutosVigencia));
        if (enviado) {
            log.info("Codigo {} enviado a {} ({})", proposito, enmascarar(destino), usaBrevo() ? "Brevo" : "SMTP");
        }
        return enviado;
    }

    /** Textos de cada tipo de correo. */
    record Plantilla(String asunto, String titulo, String explicacion, String aviso) {

        static Plantilla de(PropositoCodigo proposito) {
            return switch (proposito) {
                case CONFIRMAR_CORREO -> new Plantilla(
                        "Confirma tu correo en Cobalto",
                        "Confirma tu correo",
                        "Gracias por crear tu cuenta. Escribe este código en la aplicación para confirmar que este correo es tuyo.",
                        "Si tú no creaste una cuenta en Cobalto, ignora este mensaje: nadie podrá usar tu correo sin este código.");
                case INICIO_SESION -> new Plantilla(
                        "Tu código para iniciar sesión en Cobalto",
                        "Código de inicio de sesión",
                        "Recibimos una solicitud para iniciar sesión en tu cuenta. Escribe este código para continuar.",
                        "Si tú no intentaste iniciar sesión, alguien conoce tu contraseña: cámbiala lo antes posible.");
                case OPERACION -> new Plantilla(
                        "Código para autorizar tu operación en Cobalto",
                        "Autoriza tu operación",
                        "Escribe este código para autorizar el pago o depósito que estás haciendo en Cobalto.",
                        "Si tú no estás haciendo una operación, no compartas este código con nadie y cambia tu contraseña.");
            };
        }
    }

    static String texto(Plantilla p, String nombre, String codigo, long minutos) {
        return """
                COBALTO · %s
                ----------------------------------------

                Hola %s:

                %s

                    CÓDIGO DE SEGURIDAD:  %s

                Vigencia: %d minutos · uso único.

                %s

                Cobalto nunca te pedirá este código por teléfono, mensaje o correo.

                ----------------------------------------
                Mensaje automático de Cobalto. No respondas a este correo.
                """.formatted(p.titulo().toUpperCase(Locale.forLanguageTag("es-MX")), nombre, p.explicacion(), codigo, minutos, p.aviso());
    }

    static String html(Plantilla p, String nombre, String codigo, long minutos) {
        // Cada digito en su propia casilla; entre la tercera y la cuarta, un espacio (se lee "123 456")
        StringBuilder casillas = new StringBuilder();
        for (int i = 0; i < codigo.length(); i++) {
            if (i == 3) {
                casillas.append("<td style=\"width:14px;\">&nbsp;</td>");
            }
            casillas.append("<td align=\"center\" style=\"width:44px;height:54px;border:1px solid #cfd7e6;border-radius:8px;background:#f7f9fc;")
                    .append("font-family:'SFMono-Regular',Consolas,'Courier New',monospace;font-size:26px;font-weight:700;color:#0b1b33;\">")
                    .append(esc(codigo.substring(i, i + 1)))
                    .append("</td>");
            if (i < codigo.length() - 1 && i != 2) {
                casillas.append("<td style=\"width:6px;\"></td>");
            }
        }
        String cuerpo = """
                <p style="margin:0 0 6px;font-size:15px;line-height:1.6;color:#0b1b33;">Hola <strong>%s</strong>,</p>
                <p style="margin:0 0 26px;font-size:15px;line-height:1.6;color:#46546b;">%s</p>
                <p style="margin:0 0 10px;font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#6b7891;font-weight:600;">Código de seguridad</p>
                <table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 10px;"><tr>%s</tr></table>
                <table role="presentation" cellpadding="0" cellspacing="0" style="margin:18px 0 0;font-size:13px;color:#46546b;">
                  <tr>
                    <td style="padding:0 22px 0 0;"><span style="color:#6b7891;">Vigencia</span><br><strong style="color:#0b1b33;">%d minutos</strong></td>
                    <td style="padding:0 0 0 22px;border-left:1px solid #e3e8f1;"><span style="color:#6b7891;">Uso</span><br><strong style="color:#0b1b33;">Una sola vez</strong></td>
                  </tr>
                </table>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="margin:28px 0 0;">
                  <tr><td style="border-left:3px solid #2350d8;background:#f4f7fe;padding:14px 16px;font-size:13px;line-height:1.55;color:#33405a;">
                    <strong style="color:#0b1b33;">Aviso de seguridad.</strong> %s Cobalto nunca te pedirá este código por teléfono, mensaje o correo.
                  </td></tr>
                </table>
                """.formatted(
                esc(nombre == null ? "" : nombre), esc(p.explicacion()), casillas, minutos, esc(p.aviso()));
        return documento(p.titulo(), "Tu código es " + codigo + ". Vence en " + minutos + " minutos.",
                "Código de seguridad", "Vence en " + minutos + " min", cuerpo,
                "Recibiste este correo porque se solicitó un código para tu cuenta de Cobalto.");
    }

    /**
     * Estructura comun de todos los correos (formato de documento): franja azul, encabezado blanco con el
     * logotipo a la izquierda y el tipo de documento a la derecha, cuerpo y pie con texto legal.
     */
    static String documento(String titulo, String preencabezado, String tipoDocumento, String datoDocumento,
                            String cuerpo, String notaPie) {
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="color-scheme" content="light"><title>%1$s</title></head>
                <body style="margin:0;padding:0;background:#eef1f6;font-family:'Segoe UI',-apple-system,Roboto,Helvetica,Arial,sans-serif;color:#0b1b33;">
                  <span style="display:none;max-height:0;overflow:hidden;opacity:0;">%2$s</span>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#eef1f6;padding:36px 12px;">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;background:#ffffff;border:1px solid #dfe4ee;border-top:4px solid #2350d8;border-radius:6px;">
                        <tr>
                          <td style="padding:24px 32px 20px;border-bottom:1px solid #e9edf4;">
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"><tr>
                              <td valign="middle">
                                <table role="presentation" cellpadding="0" cellspacing="0"><tr>
                                  <td align="center" valign="middle" style="width:34px;height:34px;border-radius:8px;background:#2350d8;color:#ffffff;font-weight:700;font-size:18px;">C</td>
                                  <td style="padding-left:10px;">
                                    <div style="font-size:17px;font-weight:700;color:#0b1b33;letter-spacing:-0.2px;">Cobalto</div>
                                    <div style="font-size:11px;color:#6b7891;">Pagos de servicios y recargas</div>
                                  </td>
                                </tr></table>
                              </td>
                              <td align="right" valign="middle">
                                <div style="font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#2350d8;font-weight:700;">%3$s</div>
                                <div style="font-size:12px;color:#6b7891;margin-top:2px;">%4$s</div>
                              </td>
                            </tr></table>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:30px 32px 32px;">
                            <h1 style="margin:0 0 18px;font-size:20px;line-height:1.3;font-weight:700;color:#0b1b33;">%1$s</h1>
                            %5$s
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:18px 32px 22px;background:#f7f9fc;border-top:1px solid #e9edf4;font-size:11px;line-height:1.6;color:#7a869c;">
                            %6$s<br>
                            Este es un mensaje automático; por favor no respondas a este correo.<br>
                            <span style="color:#9aa4b6;">© Cobalto · Pagos de servicios y recargas</span>
                          </td>
                        </tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(esc(titulo), esc(preencabezado), esc(tipoDocumento), esc(datoDocumento), cuerpo, esc(notaPie));
    }

    // ======================== Ticket de pago ========================

    /** Como se ve cada resultado en el ticket: asunto, titulo, color e icono. */
    record VistaTicket(String asunto, String titulo, String color, String fondo, String icono) {

        static VistaTicket de(EstatusTransaccion estatus) {
            return switch (estatus) {
                case APLICADA -> new VistaTicket("Tu pago en Cobalto fue exitoso", "Pago exitoso", "#0f7a55", "#e3f5ee", "&#10003;");
                case RECHAZADA -> new VistaTicket("Tu pago en Cobalto fue rechazado", "Pago rechazado", "#c0261b", "#fdecea", "&#10005;");
                default -> new VistaTicket("Tu pago en Cobalto está en proceso", "Pago en proceso", "#8a5300", "#fff3d9", "&#9203;");
            };
        }
    }

    private static final DateTimeFormatter FECHA_TICKET =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, HH:mm", Locale.forLanguageTag("es-MX"));

    /**
     * Envia el ticket de un pago (exitoso, rechazado o en proceso) con la leyenda del producto.
     *
     * @return true si se envio (o se mostro en consola en modo desarrollo); false si el SMTP fallo
     */
    public boolean enviarTicket(TicketPago.Ticket t) {
        VistaTicket vista = VistaTicket.de(t.estatus());
        if (!configurado()) {
            log.warn("[MODO DESARROLLO] Correo sin configurar. Ticket {} UPC={} para <{}>", t.estatus(), t.upc(), enmascarar(t.destino()));
            return true;
        }
        boolean enviado = enviar(t.destino(), t.nombre(), vista.asunto() + " · " + t.servicio(), textoTicket(t, vista), htmlTicket(t, vista));
        if (enviado) {
            log.info("Ticket {} UPC={} enviado a {}", t.estatus(), t.upc(), enmascarar(t.destino()));
        }
        return enviado;
    }

    /** Renglones del detalle del ticket (solo los que tienen dato). */
    static List<String[]> renglones(TicketPago.Ticket t) {
        List<String[]> filas = new ArrayList<>();
        filas.add(new String[]{"Servicio", t.servicio()});
        filas.add(new String[]{"Producto", t.producto()});
        filas.add(new String[]{"Fecha", t.fecha() == null ? "" : FECHA_TICKET.format(t.fecha())});
        if (t.referencia() != null) {
            filas.add(new String[]{"Referencia", t.referencia()});
        }
        if (t.telefono() != null) {
            filas.add(new String[]{"Teléfono", t.telefono()});
        }
        if (t.folio() != null) {
            filas.add(new String[]{"Folio de autorización", t.folio()});
        }
        if (t.idTx() != null) {
            filas.add(new String[]{"Id de transacción", t.idTx()});
        }
        if (t.pin() != null && !t.pin().isBlank()) {
            filas.add(new String[]{"PIN / folio de canje", t.pin()});
        }
        filas.add(new String[]{"Identificador (UPC)", t.upc()});
        if (t.cuenta() != null && t.cuenta().length() > 4) {
            filas.add(new String[]{"Cuenta de cargo", "•••• " + t.cuenta().substring(t.cuenta().length() - 4)});
        }
        if (t.codigoRechazo() != null) {
            filas.add(new String[]{"Código de rechazo", t.codigoRechazo()});
        }
        return filas;
    }

    // ---- Comprobante para la app: mismo ticket que el correo (HTML, titulo, fecha y renglones) ----

    public static String comprobanteHtml(TicketPago.Ticket t) {
        return htmlTicket(t, VistaTicket.de(t.estatus()));
    }

    public static String tituloComprobante(EstatusTransaccion estatus) {
        return VistaTicket.de(estatus).titulo();
    }

    public static String fechaComprobante(java.time.LocalDateTime fecha) {
        return fecha == null ? "" : FECHA_TICKET.format(fecha);
    }

    public static List<String[]> filasComprobante(TicketPago.Ticket t) {
        return renglones(t);
    }

    public static String importe(BigDecimal monto) {
        return monto == null ? "" : NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(monto);
    }

    /** Datos que se muestran en fuente de codigo (folios, identificadores y cuenta). */
    private static final java.util.Set<String> DATOS_CODIGO = java.util.Set.of(
            "Referencia", "Folio de autorización", "Id de transacción", "PIN / folio de canje", "Identificador (UPC)",
            "Cuenta de cargo", "Código de rechazo");

    static String textoTicket(TicketPago.Ticket t, VistaTicket vista) {
        String linea = "----------------------------------------\n";
        StringBuilder sb = new StringBuilder();
        sb.append("COBALTO · COMPROBANTE DE OPERACIÓN\n").append(linea).append('\n');
        sb.append("Hola ").append(t.nombre()).append(":\n\n");
        sb.append("Estatus: ").append(vista.titulo()).append('\n');
        sb.append("Monto:   ").append(importe(t.monto())).append('\n');
        if (t.motivo() != null) {
            sb.append('\n').append(t.motivo()).append('\n');
        }
        if (t.estatus() == EstatusTransaccion.RECHAZADA) {
            sb.append("El importe se devolvió a tu cuenta.\n");
        }
        sb.append('\n').append("DETALLE DE LA OPERACIÓN\n").append(linea);
        for (String[] f : renglones(t)) {
            sb.append(f[0]).append(": ").append(f[1]).append('\n');
        }
        if (t.leyenda() != null) {
            sb.append('\n').append("INFORMACIÓN DEL PRODUCTO\n").append(linea).append(t.leyenda()).append('\n');
        }
        sb.append('\n').append(linea)
                .append("Conserva este comprobante para cualquier aclaración.\n")
                .append("¿No reconoces esta operación? Cambia tu contraseña y contáctanos.\n")
                .append("Mensaje automático de Cobalto. No respondas a este correo.\n");
        return sb.toString();
    }

    static String htmlTicket(TicketPago.Ticket t, VistaTicket vista) {
        StringBuilder filas = new StringBuilder();
        List<String[]> renglones = renglones(t);
        for (int i = 0; i < renglones.size(); i++) {
            String[] f = renglones.get(i);
            String borde = i < renglones.size() - 1 ? "border-bottom:1px solid #eef1f6;" : "";
            String fuente = DATOS_CODIGO.contains(f[0])
                    ? "font-family:'SFMono-Regular',Consolas,'Courier New',monospace;font-size:13px;"
                    : "font-size:14px;";
            String color = "Código de rechazo".equals(f[0]) ? vista.color() : "#0b1b33";
            filas.append("<tr><td valign=\"top\" style=\"padding:11px 0;width:44%;font-size:13px;color:#6b7891;").append(borde).append("\">")
                    .append(esc(f[0]))
                    .append("</td><td align=\"right\" valign=\"top\" style=\"padding:11px 0;").append(fuente)
                    .append("font-weight:600;color:").append(color).append(";word-break:break-all;").append(borde).append("\">")
                    .append(esc(f[1] == null ? "" : f[1]))
                    .append("</td></tr>");
        }
        String motivo = t.motivo() == null ? "" : """
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="margin:20px 0 0;">
                  <tr><td style="border-left:3px solid %s;background:%s;padding:13px 16px;font-size:13px;line-height:1.55;color:#33405a;">%s%s</td></tr>
                </table>""".formatted(vista.color(), vista.fondo(), esc(t.motivo()),
                t.estatus() == EstatusTransaccion.RECHAZADA ? " El importe se devolvió a tu cuenta." : "");
        String leyenda = t.leyenda() == null ? "" : """
                <p style="margin:28px 0 8px;font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#6b7891;font-weight:600;">Información del producto</p>
                <div style="border:1px solid #e3e8f1;border-radius:6px;padding:14px 16px;font-size:13px;line-height:1.6;color:#46546b;white-space:pre-line;">%s</div>
                """.formatted(esc(t.leyenda()));
        String cuerpo = """
                <p style="margin:0 0 22px;font-size:15px;line-height:1.6;color:#46546b;">Hola <strong style="color:#0b1b33;">%s</strong>, este es el comprobante de tu operación.</p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid #e3e8f1;border-radius:6px;">
                  <tr>
                    <td style="padding:18px 20px;">
                      <div style="font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#6b7891;font-weight:600;">Monto</div>
                      <div style="font-size:30px;font-weight:700;color:#0b1b33;letter-spacing:-0.5px;margin-top:2px;">%s</div>
                      <div style="font-size:13px;color:#6b7891;margin-top:2px;">%s · %s</div>
                    </td>
                    <td align="right" valign="top" style="padding:18px 20px;">
                      <span style="display:inline-block;padding:5px 12px;border-radius:999px;background:%s;color:%s;font-size:12px;font-weight:700;white-space:nowrap;">%s&nbsp;%s</span>
                    </td>
                  </tr>
                </table>
                %s
                <p style="margin:28px 0 4px;font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#6b7891;font-weight:600;">Detalle de la operación</p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">%s</table>
                %s
                <p style="margin:26px 0 0;font-size:13px;line-height:1.55;color:#46546b;">¿No reconoces esta operación? Cambia tu contraseña de inmediato y contáctanos.</p>
                """.formatted(
                esc(t.nombre() == null ? "" : t.nombre()), esc(importe(t.monto())), esc(t.servicio()), esc(t.producto()),
                vista.fondo(), vista.color(), vista.icono(), esc(vista.titulo()),
                motivo, filas, leyenda);
        String fecha = t.fecha() == null ? "" : FECHA_TICKET.format(t.fecha());
        return documento(vista.titulo(), vista.titulo() + " por " + importe(t.monto()) + " · " + t.servicio(),
                "Comprobante de pago", fecha, cuerpo,
                "Conserva este comprobante para cualquier aclaración. Identificador de la operación: " + t.upc() + ".");
    }

    /** Escapa solo los caracteres especiales de HTML; los acentos quedan tal cual (el correo va en UTF-8). */
    private static String esc(String texto) {
        return HtmlUtils.htmlEscape(texto, StandardCharsets.UTF_8.name());
    }

    /** n***@gmail.com: el correo completo no se escribe en los logs. */
    static String enmascarar(String correo) {
        if (correo == null || !correo.contains("@")) {
            return "***";
        }
        int arroba = correo.indexOf('@');
        return correo.charAt(0) + "***" + correo.substring(arroba);
    }
}
