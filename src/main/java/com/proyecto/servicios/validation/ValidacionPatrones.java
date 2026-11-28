package com.proyecto.servicios.validation;

/**
 * Expresiones regulares compartidas por los DTOs de entrada.
 */
public final class ValidacionPatrones {

    private ValidacionPatrones() {
    }

    /** Solo letras (incluye acentos, enie y dieresis) separadas por espacios simples. */
    /** Nombres y apellidos: solo letras del espanol (con acentos, Ü y Ñ) y espacios simples; sin numeros, simbolos ni emojis. */
    public static final String NOMBRE_PERSONA = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+( [A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+)*$";

    public static final String SOLO_LETRAS = "^\\p{L}+( \\p{L}+)*$";

    /**
     * CURP oficial: 4 letras, fecha AAMMDD valida, sexo (H/M/X), entidad federativa,
     * 3 consonantes internas, homoclave y digito verificador.
     */
    public static final String CURP = "^[A-Z][AEIOUX][A-Z]{2}\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])[HMX]"
            + "(AS|BC|BS|CC|CL|CM|CS|CH|DF|DG|GT|GR|HG|JC|MC|MN|MS|NT|NL|OC|PL|QT|QR|SP|SL|SR|TC|TS|TL|VZ|YN|ZS|NE)"
            + "[B-DF-HJ-NP-TV-Z]{3}[0-9A-Z]\\d$";

    /** RFC: 3 letras (moral, 12 car.) o 4 letras (fisica, 13 car.), fecha AAMMDD valida y homoclave. */
    public static final String RFC = "^[A-Z&Ñ]{3,4}\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])[A-Z0-9]{3}$";

    /** Correo con dominio que contiene al menos un punto (mas estricto que @Email). */
    public static final String CORREO = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    /** Texto libre con al menos un caracter distinto de espacio. */
    public static final String TEXTO_NO_VACIO = "^(?s).*\\S.*$";

    /** 10 digitos, sin ser solo ceros. */
    public static final String TELEFONO = "^(?!0+$)\\d{10}$";

    /** Referencia de pago: 4 a 60 letras, numeros, "-" o "_", sin ser solo ceros. */
    public static final String REFERENCIA = "^(?!0+$)[A-Za-z0-9_-]{4,60}$";

    /** Codigo postal de cualquier pais: 3 a 10 caracteres alfanumericos, con espacios o guiones intermedios. */
    public static final String CODIGO_POSTAL = "^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$";

    /** Codigo postal de Mexico: exactamente 5 digitos. */
    public static final String CODIGO_POSTAL_MX = "^\\d{5}$";

    /** Nombre de pais: letras con espacios, guiones, apostrofos, puntos, comas o parentesis (p. ej. "Guinea-Bisáu"). */
    public static final String PAIS = "^\\p{L}[\\p{L} .,'()-]{1,49}$";

    public static final String NUMERO_CUENTA = "^\\d{16}$";

    /** 8 a 64 caracteres sin espacios, con al menos una mayuscula, una minuscula, un digito y un caracter especial. */
    public static final String CONTRASENA = "^(?=.*\\p{Lu})(?=.*\\p{Ll})(?=.*\\d)(?=.*[@$!%*?&.#_-])\\S{12,100}$";

    /** Codigo de la app autenticadora (TOTP). */
    public static final String CODIGO_A2F = "^\\d{6}$";
}
