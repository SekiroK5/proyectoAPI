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
                Hola %s:

                %s

                Tu código: %s

                Vence en %d minutos y solo se puede usar una vez.

                %s

                Nunca te pediremos este código por teléfono ni por mensaje.
                — Cobalto
                """.formatted(nombre, p.explicacion(), codigo, minutos, p.aviso());
    }

    static String html(Plantilla p, String nombre, String codigo, long minutos) {
        String codigoSeparado = codigo.substring(0, 3) + "&nbsp;" + codigo.substring(3);
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>%1$s</title></head>
                <body style="margin:0;padding:0;background:#f4f6fb;font-family:'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0b1b33;">
                  <span style="display:none;max-height:0;overflow:hidden;opacity:0;">Tu código es %2$s. Vence en %3$d minutos.</span>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f6fb;padding:32px 12px;">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:18px;overflow:hidden;border:1px solid #e3e8f1;">
                        <tr>
                          <td bgcolor="#0b1b33" style="background:#0b1b33;background-image:linear-gradient(135deg,#0b1b33,#1a3fb8);padding:26px 32px;">
                            <table role="presentation" cellpadding="0" cellspacing="0"><tr>
                              <td style="width:40px;height:40px;border-radius:11px;background:#2350d8;color:#ffffff;font-weight:800;font-size:20px;text-align:center;">C</td>
                              <td style="padding-left:12px;color:#ffffff;font-size:20px;font-weight:800;">Cobalto</td>
                            </tr></table>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:32px;">
                            <h1 style="margin:0 0 12px;font-size:22px;line-height:1.3;color:#0b1b33;">%1$s</h1>
                            <p style="margin:0 0 6px;font-size:15px;line-height:1.55;">Hola %4$s,</p>
                            <p style="margin:0 0 24px;font-size:15px;line-height:1.55;color:#3b4659;">%5$s</p>
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                              <tr><td align="center" style="background:#ebf0fe;border-radius:14px;padding:22px 12px;">
                                <div style="font-size:13px;color:#5b667d;margin-bottom:6px;">Tu código de verificación</div>
                                <div style="font-family:'Courier New',Consolas,monospace;font-size:36px;font-weight:700;letter-spacing:6px;color:#2350d8;">%6$s</div>
                                <div style="font-size:13px;color:#5b667d;margin-top:8px;">Vence en %3$d minutos · solo se puede usar una vez</div>
                              </td></tr>
                            </table>
                            <p style="margin:24px 0 0;font-size:13px;line-height:1.55;color:#5b667d;">%7$s</p>
                            <p style="margin:12px 0 0;font-size:13px;line-height:1.55;color:#5b667d;">Nunca te pediremos este código por teléfono ni por mensaje.</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:18px 32px;background:#f7f9fc;border-top:1px solid #e3e8f1;font-size:12px;color:#8a93a6;text-align:center;">
                            Este es un mensaje automático de Cobalto. No respondas a este correo.
                          </td>
                        </tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(
                HtmlUtils.htmlEscape(p.titulo()), codigo, minutos, HtmlUtils.htmlEscape(nombre == null ? "" : nombre),
                HtmlUtils.htmlEscape(p.explicacion()), codigoSeparado, HtmlUtils.htmlEscape(p.aviso()));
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

    static String importe(BigDecimal monto) {
        return monto == null ? "" : NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(monto);
    }

    static String textoTicket(TicketPago.Ticket t, VistaTicket vista) {
        StringBuilder sb = new StringBuilder();
        sb.append("Hola ").append(t.nombre()).append(":\n\n").append(vista.titulo()).append(": ").append(importe(t.monto())).append("\n");
        if (t.motivo() != null) {
            sb.append(t.motivo()).append('\n');
        }
        if (t.estatus() == EstatusTransaccion.RECHAZADA) {
            sb.append("El importe se devolvió a tu cuenta.\n");
        }
        sb.append('\n');
        for (String[] f : renglones(t)) {
            sb.append(f[0]).append(": ").append(f[1]).append('\n');
        }
        if (t.leyenda() != null) {
            sb.append("\nInformación del producto:\n").append(t.leyenda()).append('\n');
        }
        sb.append("\nSi no reconoces esta operación, cambia tu contraseña y contáctanos.\n— Cobalto\n");
        return sb.toString();
    }

    static String htmlTicket(TicketPago.Ticket t, VistaTicket vista) {
        StringBuilder filas = new StringBuilder();
        for (String[] f : renglones(t)) {
            filas.append("<tr><td style=\"padding:8px 0;color:#5b667d;font-size:14px;border-bottom:1px solid #eef1f7;\">")
                    .append(esc(f[0]))
                    .append("</td><td align=\"right\" style=\"padding:8px 0;font-size:14px;font-weight:600;color:#0b1b33;border-bottom:1px solid #eef1f7;word-break:break-all;\">")
                    .append(esc(f[1] == null ? "" : f[1]))
                    .append("</td></tr>");
        }
        String motivo = t.motivo() == null ? "" : "<p style=\"margin:14px 0 0;font-size:14px;line-height:1.5;color:" + vista.color() + ";\">"
                + esc(t.motivo())
                + (t.estatus() == EstatusTransaccion.RECHAZADA ? " El importe se devolvió a tu cuenta." : "") + "</p>";
        String leyenda = t.leyenda() == null ? "" : """
                <div style="margin-top:22px;background:#f7f9fc;border-radius:14px;padding:16px 18px;">
                  <div style="font-size:13px;font-weight:700;color:#0b1b33;margin-bottom:6px;">Información del producto</div>
                  <div style="font-size:13px;line-height:1.55;color:#3b4659;white-space:pre-line;">%s</div>
                </div>""".formatted(esc(t.leyenda()));
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>%1$s</title></head>
                <body style="margin:0;padding:0;background:#f4f6fb;font-family:'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0b1b33;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f6fb;padding:32px 12px;">
                    <tr><td align="center">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#ffffff;border-radius:18px;overflow:hidden;border:1px solid #e3e8f1;">
                        <tr>
                          <td bgcolor="#0b1b33" style="background:#0b1b33;background-image:linear-gradient(135deg,#0b1b33,#1a3fb8);padding:26px 32px;">
                            <table role="presentation" cellpadding="0" cellspacing="0"><tr>
                              <td style="width:40px;height:40px;border-radius:11px;background:#2350d8;color:#ffffff;font-weight:800;font-size:20px;text-align:center;">C</td>
                              <td style="padding-left:12px;color:#ffffff;font-size:20px;font-weight:800;">Cobalto</td>
                            </tr></table>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:32px;">
                            <p style="margin:0 0 18px;font-size:15px;">Hola %2$s, este es el ticket de tu operación.</p>
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                              <tr><td align="center" style="background:%3$s;border-radius:16px;padding:22px 12px;">
                                <div style="display:inline-block;width:46px;height:46px;line-height:46px;border-radius:50%%;background:%4$s;color:#ffffff;font-size:22px;font-weight:700;">%5$s</div>
                                <div style="font-size:18px;font-weight:800;color:%4$s;margin-top:10px;">%1$s</div>
                                <div style="font-size:30px;font-weight:800;color:#0b1b33;margin-top:4px;">%6$s</div>
                              </td></tr>
                            </table>
                            %7$s
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="margin-top:18px;">%8$s</table>
                            %9$s
                            <p style="margin:22px 0 0;font-size:13px;line-height:1.55;color:#5b667d;">Si no reconoces esta operación, cambia tu contraseña y contáctanos.</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:18px 32px;background:#f7f9fc;border-top:1px solid #e3e8f1;font-size:12px;color:#8a93a6;text-align:center;">
                            Este es un mensaje automático de Cobalto. No respondas a este correo.
                          </td>
                        </tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(
                esc(vista.titulo()), esc(t.nombre() == null ? "" : t.nombre()),
                vista.fondo(), vista.color(), vista.icono(), esc(importe(t.monto())),
                motivo, filas, leyenda);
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
