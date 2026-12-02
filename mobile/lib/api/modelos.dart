/// Modelos de la API (mismo contrato que la app web). Los importes llegan como texto ("10.00").
library;

double? _numero(dynamic valor) {
  if (valor == null) return null;
  if (valor is num) return valor.toDouble();
  return double.tryParse(valor.toString());
}

int _entero(dynamic valor) => valor is int ? valor : int.tryParse('$valor') ?? 0;

String? _texto(dynamic valor) => valor?.toString();

class Producto {
  Producto.fromJson(Map<String, dynamic> j)
      : idServicio = _entero(j['idServicio']),
        idProducto = _entero(j['idProducto']),
        idCatTipoServicio = j['idCatTipoServicio'] as int?,
        servicio = _texto(j['servicio']) ?? 'Servicio',
        producto = _texto(j['producto']) ?? '',
        precio = _numero(j['precio']),
        tipoReferencia = _texto(j['tipoReferencia']),
        logoUrl = _texto(j['logoUrl']),
        imagenReferenciaUrl = _texto(j['imagenReferenciaUrl']),
        categoria = _texto(j['categoria']) ?? 'Otros',
        tipoOperacion = _texto(j['tipoOperacion']) ?? 'NO_SOPORTADA',
        legend = _texto(j['legend']),
        verificableEnGestoPago = j['verificableEnGestoPago'] == true;

  final int idServicio;
  final int idProducto;
  final int? idCatTipoServicio;
  final String servicio;
  final String producto;
  final double? precio;
  final String? tipoReferencia;
  final String? logoUrl;
  final String? imagenReferenciaUrl;
  final String categoria;
  final String tipoOperacion;
  final String? legend;
  final bool verificableEnGestoPago;

  bool get esServicio => tipoOperacion == 'PAGO_SERVICIO';
  bool get esRecarga => tipoOperacion == 'RECARGA';

  /// Tarjetas de regalo y PINes (categorias 10 y 11): GestoPago no requiere telefono.
  bool get sinTelefono => idCatTipoServicio == 10 || idCatTipoServicio == 11;

  /// La referencia del servicio es un telefono de 10 digitos.
  bool get referenciaEsTelefono => tipoReferencia == 'a';
}

class LoginRespuesta {
  LoginRespuesta.fromJson(Map<String, dynamic> j)
      : siguientePaso = j['siguientePaso'] as String,
        tokenTemporal = j['tokenTemporal'] as String;

  /// VERIFICAR_CORREO, CONFIGURAR_A2F o VERIFICAR_A2F.
  final String siguientePaso;
  final String tokenTemporal;
}

class ConfiguracionA2F {
  ConfiguracionA2F.fromJson(Map<String, dynamic> j)
      : secreto = j['secreto'] as String,
        uriOtpauth = j['uriOtpauth'] as String;

  final String secreto;
  final String uriOtpauth;
}

class TokenRespuesta {
  TokenRespuesta.fromJson(Map<String, dynamic> j)
      : tokenAcceso = j['tokenAcceso'] as String,
        expiraEnSegundos = _entero(j['expiraEnSegundos']),
        nombreUsuario = j['nombreUsuario'] as String,
        numeroCuenta = j['numeroCuenta'] as String,
        tokenRenovacion = j['tokenRenovacion'] as String?,
        renovacionExpiraEnSegundos = j['renovacionExpiraEnSegundos'] == null ? 0 : _entero(j['renovacionExpiraEnSegundos']);

  final String tokenAcceso;
  final int expiraEnSegundos;
  final String nombreUsuario;
  final String numeroCuenta;
  final String? tokenRenovacion;
  final int renovacionExpiraEnSegundos;
}

class Verificacion {
  Verificacion.fromJson(Map<String, dynamic> j)
      : folio = j['folio'] as String,
        resultado = j['resultado'] as String,
        verificadaConGestoPago = j['verificadaConGestoPago'] == true,
        mensaje = _texto(j['mensaje']),
        saldoPendiente = _numero(j['saldoPendiente']),
        referencia = j['referencia'] as String;

  final String folio;

  /// VALIDA o FORMATO_VALIDO (una INVALIDA llega como error 422).
  final String resultado;
  final bool verificadaConGestoPago;
  final String? mensaje;
  final double? saldoPendiente;
  final String referencia;
}

class Transaccion {
  Transaccion.fromJson(Map<String, dynamic> j)
      : id = _entero(j['id']),
        upc = _texto(j['upc']) ?? '',
        estatus = _texto(j['estatus']) ?? 'PENDIENTE',
        idServicio = _entero(j['idServicio']),
        servicio = _texto(j['servicio']),
        producto = _texto(j['producto']),
        logoUrl = _texto(j['logoUrl']),
        telefono = _texto(j['telefono']),
        referencia = _texto(j['referencia']),
        monto = _numero(j['monto']) ?? 0,
        saldoCuenta = _numero(j['saldoCuenta']),
        numAutorizacion = _texto(j['numAutorizacion']),
        idTx = _texto(j['idTx']),
        pin = _texto(j['pin']),
        numeroCuenta = _texto(j['numeroCuenta']),
        mensajeGestoPago = _texto(j['mensajeGestoPago']),
        fecha = DateTime.tryParse('${j['fecha']}');

  final int id;
  final String upc;

  /// APLICADA, RECHAZADA, PENDIENTE, PENDIENTE_CONFIRMACION o REVISION_MANUAL.
  final String estatus;
  final int idServicio;
  final String? servicio;
  final String? producto;
  final String? logoUrl;
  final String? telefono;
  final String? referencia;
  final double monto;
  final double? saldoCuenta;
  final String? numAutorizacion;
  final String? idTx;
  final String? pin;
  final String? numeroCuenta;
  final String? mensajeGestoPago;
  final DateTime? fecha;

  String get nombreServicio => servicio ?? 'Servicio $idServicio';

  String get folio => numAutorizacion != null && numAutorizacion != '-1' ? numAutorizacion! : 'Sin folio';

  /// GestoPago responde -1 al rechazar: es el unico codigo de rechazo que se muestra.
  bool get rechazoMenosUno => estatus == 'RECHAZADA' && numAutorizacion?.trim() == '-1';
}

class Pagina<T> {
  Pagina.fromJson(Map<String, dynamic> j, T Function(Map<String, dynamic>) mapeo)
      : contenido = (j['contenido'] as List).map((e) => mapeo(e as Map<String, dynamic>)).toList(),
        pagina = _entero(j['pagina']),
        totalPaginas = _entero(j['totalPaginas']);

  final List<T> contenido;
  final int pagina;
  final int totalPaginas;
}

class Cuenta {
  Cuenta.fromJson(Map<String, dynamic> j)
      : numeroCuenta = j['numeroCuenta'] as String,
        saldo = _numero(j['saldo']) ?? 0,
        estatus = _texto(j['estatus']) ?? '',
        limiteDeposito = _numero(j['limiteDeposito']),
        depositadoEnElMes = _numero(j['depositadoEnElMes']),
        disponibleParaDepositar = _numero(j['disponibleParaDepositar']);

  final String numeroCuenta;
  final double saldo;
  final String estatus;

  /// Ingreso mensual declarado: lo maximo que puede depositar en un mes.
  final double? limiteDeposito;

  /// Lo que ya deposito en el mes en curso.
  final double? depositadoEnElMes;

  /// Lo que todavia puede depositar este mes.
  final double? disponibleParaDepositar;
}

/// Catalogos de datos personales del registro: (valor, texto) para sexo y estado civil.
class CatalogosPersonales {
  const CatalogosPersonales(this.sexos, this.estadosCiviles, this.nacionalidades, this.ocupaciones,
      [this.rangosIngreso = _rangosBase]);

  CatalogosPersonales.fromJson(Map<String, dynamic> j)
      : sexos = _opciones(j['sexos']),
        estadosCiviles = _opciones(j['estadosCiviles']),
        nacionalidades = List<String>.from(j['nacionalidades'] as List? ?? const []),
        ocupaciones = List<String>.from(j['ocupaciones'] as List? ?? const []),
        rangosIngreso = j['rangosIngreso'] == null ? _rangosBase : _opciones(j['rangosIngreso']);

  /// Rangos de ingreso mensual de respaldo: el valor es el tope del rango.
  static const _rangosBase = [
    ('10000.00', r'$1 a $10,000'), ('20000.00', r'$10,001 a $20,000'), ('30000.00', r'$20,001 a $30,000'),
    ('40000.00', r'$30,001 a $40,000'), ('50000.00', r'$40,001 a $50,000'), ('60000.00', r'$50,001 a $60,000'),
    ('70000.00', r'$60,001 a $70,000'), ('80000.00', r'$70,001 a $80,000'), ('90000.00', r'$80,001 a $90,000'),
    ('100000.00', r'$90,001 a $100,000'), ('1000000.00', r'Más de $100,000'),
  ];

  /// Respaldo por si la API de catalogos no responde.
  static const base = CatalogosPersonales(
    [('M', 'Masculino'), ('F', 'Femenino'), ('O', 'Otro')],
    [('SOLTERO', 'Soltero(a)'), ('CASADO', 'Casado(a)'), ('DIVORCIADO', 'Divorciado(a)'), ('VIUDO', 'Viudo(a)'), ('UNION_LIBRE', 'Unión libre')],
    ['Mexicana', 'Otra'],
    ['Empleado(a)', 'Estudiante', 'Comerciante', 'Otra'],
  );

  final List<(String, String)> sexos;
  final List<(String, String)> estadosCiviles;
  final List<String> nacionalidades;
  final List<String> ocupaciones;

  /// Rangos de ingreso mensual (valor = tope del rango, limita cada deposito).
  final List<(String, String)> rangosIngreso;

  static List<(String, String)> _opciones(Object? lista) => [
        for (final o in (lista as List? ?? const [])) ((o as Map<String, dynamic>)['valor'] as String, o['texto'] as String),
      ];
}

/// Comprobante de un pago: el mismo ticket que se manda por correo (POST /api/v1/transaccion/comprobante).
class Comprobante {
  Comprobante.fromJson(Map<String, dynamic> j)
      : titulo = _texto(j['titulo']) ?? '',
        estatus = _texto(j['estatus']) ?? '',
        importe = _texto(j['importe']) ?? '',
        servicio = _texto(j['servicio']) ?? '',
        producto = _texto(j['producto']) ?? '',
        fecha = _texto(j['fecha']) ?? '',
        motivo = _texto(j['motivo']),
        importeDevuelto = j['importeDevuelto'] == true,
        filas = [
          for (final f in (j['filas'] as List? ?? const []))
            ((f as Map<String, dynamic>)['etiqueta'] as String, (f['valor'] ?? '').toString()),
        ],
        leyenda = _texto(j['leyenda']),
        upc = _texto(j['upc']) ?? '',
        html = _texto(j['html']) ?? '',
        nombreArchivo = _texto(j['nombreArchivo']) ?? 'comprobante.html';

  final String titulo;
  final String estatus;
  final String importe;
  final String servicio;
  final String producto;
  final String fecha;
  final String? motivo;
  final bool importeDevuelto;
  final List<(String, String)> filas;
  final String? leyenda;
  final String upc;
  final String html;
  final String nombreArchivo;
}
