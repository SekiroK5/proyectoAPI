import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../api/api_cliente.dart';
import '../api/modelos.dart';
import '../ui/claves.dart';
import '../ui/comunes.dart';
import '../ui/dependencias.dart';

/// Lo que el registro le devuelve al login: usuario para prellenar y el mensaje de la API.
class RegistroCompletado {
  const RegistroCompletado(this.usuario, this.mensaje, [this.tokenVerificacion]);

  final String usuario;
  final String mensaje;

  /// Token temporal para confirmar el correo en ese momento.
  final String? tokenVerificacion;
}

/// Reglas del registro (las mismas que la API y la web). Devuelven el mensaje de lo que falta o null.
class ReglasRegistro {
  ReglasRegistro._();

  static final _curp = RegExp(
    r'^[A-Z][AEIOUX][A-Z]{2}\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])[HMX]'
    r'(AS|BC|BS|CC|CL|CM|CS|CH|DF|DG|GT|GR|HG|JC|MC|MN|MS|NT|NL|OC|PL|QT|QR|SP|SL|SR|TC|TS|TL|VZ|YN|ZS|NE)'
    r'[B-DF-HJ-NP-TV-Z]{3}[0-9A-Z]\d$',
  );
  static final _rfc = RegExp(r'^[A-Z&Ñ]{3,4}\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])[A-Z0-9]{3}$');
  static final _correo = RegExp(r'^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$');
  static final _cpGeneral = RegExp(r'^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$');

  static final requisitos = <(String, bool Function(String))>[
    ('De 12 a 100 caracteres', (c) => c.length >= 12 && c.length <= 100),
    ('Una mayúscula', (c) => RegExp(r'\p{Lu}', unicode: true).hasMatch(c)),
    ('Una minúscula', (c) => RegExp(r'\p{Ll}', unicode: true).hasMatch(c)),
    ('Un número', (c) => RegExp(r'\d').hasMatch(c)),
    ('Un carácter especial (@\$!%*?&.#_-)', (c) => RegExp(r'[@$!%*?&.#_-]').hasMatch(c)),
    ('Sin espacios', (c) => c.isNotEmpty && !c.contains(RegExp(r'\s'))),
  ];

  /// Nombre o apellido: solo letras del espanol (con acentos, Ü y Ñ) y espacios simples.
  static String? Function(String) nombre({bool obligatorio = true, int minimo = 2, int maximo = 50}) => (v) {
    final t = v.trim();
    if (t.isEmpty) return obligatorio ? 'Obligatorio.' : null;
    if (!RegExp(r'^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]+$').hasMatch(t)) return 'Solo letras y espacios, sin números ni símbolos.';
    if (t.contains('  ')) return 'Sin espacios dobles.';
    if (t.length < minimo) return 'Mínimo $minimo letras.';
    return t.length > maximo ? 'Máximo $maximo letras.' : null;
  };

  static String? Function(String) obligatorio([int minimo = 1]) => (v) {
    final t = v.trim();
    if (t.isEmpty) return 'Obligatorio.';
    return t.length < minimo ? 'Mínimo $minimo caracteres.' : null;
  };

  static String? curp(String v) {
    if (v.isEmpty) return 'Obligatoria.';
    if (v.length < 18) return 'Faltan ${18 - v.length} caracteres (son 18).';
    return _curp.hasMatch(v) ? null : 'No cumple el formato oficial de la CURP.';
  }

  static String? rfc(String v) {
    if (v.isEmpty) return 'Obligatorio.';
    if (v.length < 12) return 'Faltan ${12 - v.length} caracteres (son 12 o 13).';
    return _rfc.hasMatch(v) ? null : 'No cumple el formato oficial del RFC.';
  }

  static String? correo(String v) {
    final t = v.trim();
    if (t.isEmpty) return 'Obligatorio.';
    return _correo.hasMatch(t) ? null : 'Escriba un correo válido, por ejemplo nombre@dominio.com.';
  }

  static String? usuario(String v) {
    final t = v.trim();
    if (t.isEmpty) return 'Obligatorio.';
    if (!RegExp(r'^[a-zA-Z0-9._-]+$').hasMatch(t)) return 'Solo letras, números, ".", "_" o "-".';
    return t.length < 4 ? 'Mínimo 4 caracteres (lleva ${t.length}).' : null;
  }

  static String? contrasena(String v) {
    final faltan = [
      for (final (texto, cumple) in requisitos)
        if (!cumple(v)) texto.toLowerCase(),
    ];
    return faltan.isEmpty ? null : 'Falta: ${faltan.join(', ')}.';
  }

  static String? Function(String) telefono({bool obligatorio = true}) => (v) {
    if (v.isEmpty) return obligatorio ? 'Obligatorio.' : null;
    if (v.length < 10) return 'Faltan ${10 - v.length} dígitos (son 10).';
    return RegExp(r'^0+$').hasMatch(v) ? 'No puede ser solo ceros.' : null;
  };

  static String? codigoPostal(String v, {required bool mexico}) {
    if (v.isEmpty) return 'Obligatorio.';
    if (mexico) return RegExp(r'^\d{5}$').hasMatch(v) ? null : 'En México son 5 dígitos (lleva ${v.length}).';
    return _cpGeneral.hasMatch(v) ? null : 'De 3 a 10 letras o números.';
  }

  static String? ingreso(String v) {
    if (v.isEmpty) return 'Obligatorio.';
    if (!RegExp(r'^\d{1,10}(\.\d{1,2})?$').hasMatch(v)) return 'Solo números, con máximo 2 decimales.';
    return (double.tryParse(v) ?? 0) > 0 ? null : 'Debe ser mayor a cero.';
  }

  /// Limites del rango de ingreso (mismas reglas que la API): $1 en el primero y "Más de $100,000" sin tope.
  static (double, double) limitesRango(String tope) {
    final t = double.parse(tope);
    if (t >= 1000000) return (100001, double.infinity);
    return (t == 10000 ? 1 : t - 9999, t);
  }

  /// El ingreso real debe caer dentro del rango elegido.
  static String? ingresoEnRango(String v, String tope) {
    final formato = ingreso(v);
    if (formato != null) return v.isEmpty ? 'Escriba cuánto gana al mes.' : formato;
    final (minimo, maximo) = limitesRango(tope);
    final valor = double.parse(v);
    if (valor < minimo) return 'Según el rango que eligió, no puede ser menos de ${_pesos(minimo)}.';
    return valor > maximo ? 'Según el rango que eligió, no puede ser más de ${_pesos(maximo)}.' : null;
  }

  static String textoRango(String tope) {
    final (minimo, maximo) = limitesRango(tope);
    return maximo.isFinite ? 'Entre ${_pesos(minimo)} y ${_pesos(maximo)}.' : '${_pesos(minimo)} o más.';
  }

  static String _pesos(double v) {
    final entero = v.round().toString().replaceAllMapped(RegExp(r'\B(?=(\d{3})+(?!\d))'), (_) => ',');
    return '\$$entero';
  }
}

/// Registro de un cliente nuevo. Crea el usuario y su cuenta; las mismas credenciales sirven en web y movil.
/// Cada campo se valida mientras se escribe: en rojo hasta que cumple la regla y con una palomita al cumplirla.
class PantallaRegistro extends StatefulWidget {
  const PantallaRegistro({super.key, this.pasoInicial = 0});

  /// Paso con el que abre la pantalla (las pruebas lo usan para revisar un paso directamente).
  @visibleForTesting
  final int pasoInicial;

  @override
  State<PantallaRegistro> createState() => _PantallaRegistroState();
}

class _PantallaRegistroState extends State<PantallaRegistro> {
  final _form = GlobalKey<FormState>();
  final _c = <String, TextEditingController>{};
  CatalogosPersonales _personales = CatalogosPersonales.base;
  List<(String, String)>? _paises;
  List<String> _estados = const [];
  List<String> _ciudades = const [];
  List<String> _lugaresCp = const [];
  String? _avisoCp;

  /// Municipio que dio el codigo postal (catalogo SEPOMEX): estado y municipio se llenan solos.
  String? _municipioDelCp;
  bool _cambiarUbicacion = false;
  bool _coloniaOtra = false;
  String? _rangoIngreso;
  Timer? _esperaCp;

  String _sexo = 'M';
  String _estadoCivil = 'SOLTERO';
  String _nacionalidad = 'Mexicana';
  String? _ocupacion;
  String _paisCodigo = 'MX';
  String _paisNombre = 'México';
  DateTime? _nacimiento;
  bool _fechaTocada = false;
  String? _error;
  String? _entidad;
  bool _curpManual = false;
  bool _rfcManual = false;

  /// Disponibilidad de correo, usuario, CURP y RFC: 'revisando', 'libre' u 'ocupado'.
  final _disponibilidad = <String, String>{};
  final _esperasRevision = <String, Timer>{};
  final _ultimoRevisado = <String, String>{};

  static const _mensajesOcupado = {
    'correo': 'Este correo ya está registrado. Use otro o inicie sesión.',
    'usuario': 'Este nombre de usuario ya está en uso. Elija otro.',
    'curp': 'Ya existe una cuenta con esta CURP.',
    'rfc': 'Ya existe una cuenta con este RFC.',
  };
  bool _enviando = false;
  late int _paso = widget.pasoInicial;

  /// Campos de contraseña que la persona eligió mostrar.
  final _visibles = <String>{};

  static const _titulos = ['Datos personales', 'Acceso y contacto', 'Domicilio', 'Información laboral'];
  static const _etiquetasPasos = ['Personales', 'Contacto', 'Domicilio', 'Laboral'];

  /// Ancho de cada campo: columnas de 340 en pantallas anchas y todo el ancho en telefonos.
  double get _anchoCompleto => MediaQuery.sizeOf(context).width - 32;
  double get _ancho => _anchoCompleto < 340 ? _anchoCompleto : 340;

  bool get _mexico => _paisCodigo == 'MX';

  TextEditingController _ctl(String campo, [String inicial = '']) =>
      _c.putIfAbsent(campo, () => TextEditingController(text: inicial));

  String _v(String campo) => _ctl(campo).text.trim();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _cargarCatalogos());
    _ctl('cp').addListener(_buscarCodigoPostal);
    _ctl('correo').addListener(
      () => _revisarDisponibilidad('correo', _v('correo').toLowerCase(), ReglasRegistro.correo(_v('correo')) == null),
    );
    _ctl('usuario').addListener(
      () =>
          _revisarDisponibilidad('usuario', _v('usuario').toLowerCase(), ReglasRegistro.usuario(_v('usuario')) == null),
    );
    for (final campo in [
      'nombre',
      'segundoNombre',
      'apellidoPaterno',
      'apellidoMaterno',
      'curpFin',
      'rfcHomoclave',
      'curp',
      'rfc',
    ]) {
      _ctl(campo).addListener(_revisarClaves);
    }
  }

  DatosClave get _datosClave => DatosClave(
    nombre: _v('nombre'),
    segundoNombre: _v('segundoNombre'),
    apellidoPaterno: _v('apellidoPaterno'),
    apellidoMaterno: _v('apellidoMaterno'),
    fechaNacimiento: _nacimiento,
    sexo: _sexo,
    entidad: _entidad,
  );

  /// CURP y RFC completos: calculados + lo que escribio la persona, o lo que escribio completo.
  String get _curpFinal {
    if (_curpManual) return _v('curp').toUpperCase();
    final base = curpBase(_datosClave);
    return base == null ? '' : base + _v('curpFin').toUpperCase();
  }

  String get _rfcFinal {
    if (_rfcManual) return _v('rfc').toUpperCase();
    final base = rfcBase(_datosClave);
    return base == null ? '' : base + _v('rfcHomoclave').toUpperCase();
  }

  void _revisarClaves() {
    _revisarDisponibilidad('curp', _curpFinal, ReglasRegistro.curp(_curpFinal) == null);
    _revisarDisponibilidad('rfc', _rfcFinal, ReglasRegistro.rfc(_rfcFinal) == null);
  }

  /// Pregunta a la API si el dato ya esta registrado, 600 ms despues de dejar de escribir.
  void _revisarDisponibilidad(String campo, String valor, bool formatoValido) {
    if (!formatoValido) {
      _esperasRevision[campo]?.cancel();
      _ultimoRevisado.remove(campo);
      if (_disponibilidad.remove(campo) != null && mounted) setState(() {});
      return;
    }
    if (_ultimoRevisado[campo] == valor) return;
    _ultimoRevisado[campo] = valor;
    _esperasRevision[campo]?.cancel();
    setState(() => _disponibilidad[campo] = 'revisando');
    _esperasRevision[campo] = Timer(const Duration(milliseconds: 600), () async {
      try {
        final libre = await Dependencias.of(context).servicios.disponible(campo, valor);
        if (mounted && _ultimoRevisado[campo] == valor) {
          setState(() => _disponibilidad[campo] = libre ? 'libre' : 'ocupado');
        }
      } on ApiException catch (e) {
        if (!mounted || _ultimoRevisado[campo] != valor) return;
        setState(() {
          if (e.status == 400) {
            // El dato no es valido aunque tenga buen formato (p. ej. el dominio del correo no existe)
            _disponibilidad[campo] = 'invalido';
            _mensajesInvalidos[campo] = e.mensaje;
          } else {
            _disponibilidad.remove(campo);
          }
        });
      } catch (_) {
        // Si no se pudo revisar, se deja pasar: la API lo vuelve a validar al crear la cuenta
        if (mounted && _ultimoRevisado[campo] == valor) setState(() => _disponibilidad.remove(campo));
      }
    });
  }

  /// Error por dato ya registrado (se muestra en el campo aunque la regla de formato se cumpla).
  String? _ocupado(String campo) => switch (_disponibilidad[campo]) {
    'ocupado' => _mensajesOcupado[campo],
    'invalido' => _mensajesInvalidos[campo],
    _ => null,
  };

  final _mensajesInvalidos = <String, String>{};

  @override
  void dispose() {
    _esperaCp?.cancel();
    for (final t in _esperasRevision.values) {
      t.cancel();
    }
    for (final c in _c.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _cargarCatalogos() async {
    final servicios = Dependencias.of(context).servicios;
    try {
      final p = await servicios.catalogosPersonales();
      if (mounted) setState(() => _personales = p);
    } catch (_) {
      // Se quedan los catalogos de respaldo
    }
    try {
      final paises = await servicios.paises();
      if (mounted) setState(() => _paises = paises);
    } catch (_) {
      // Sin catalogo de paises: el pais se queda en Mexico
    }
    await _cargarEstados();
  }

  Future<void> _cargarEstados() async {
    setState(() {
      _estados = const [];
      _ciudades = const [];
    });
    try {
      final estados = await Dependencias.of(context).servicios.estados(_paisCodigo);
      if (mounted) setState(() => _estados = estados);
    } catch (_) {
      // El estado se escribe a mano
    }
  }

  Future<void> _cargarCiudades(String estado) async {
    setState(() => _ciudades = const []);
    try {
      final ciudades = await Dependencias.of(context).servicios.ciudades(_paisCodigo, estado);
      if (mounted) setState(() => _ciudades = ciudades);
    } catch (_) {
      // La ciudad se escribe a mano
    }
  }

  void _buscarCodigoPostal() {
    _esperaCp?.cancel();
    final cp = _v('cp');
    if (ReglasRegistro.codigoPostal(cp, mexico: _mexico) != null) {
      if (_lugaresCp.isNotEmpty || _avisoCp != null || _municipioDelCp != null) {
        setState(() {
          _lugaresCp = const [];
          _avisoCp = null;
          _municipioDelCp = null;
        });
      }
      return;
    }
    _esperaCp = Timer(const Duration(milliseconds: 400), () async {
      try {
        final (estado, municipio, lugares) = await Dependencias.of(context).servicios.codigoPostal(_paisCodigo, cp);
        if (!mounted) return;
        setState(() {
          _lugaresCp = lugares;
          _municipioDelCp = municipio;
          _cambiarUbicacion = false;
          _coloniaOtra = false;
          _avisoCp = _mexico && lugares.length > 1
              ? 'Este código postal tiene ${lugares.length} colonias: elija la suya.'
              : null;
          // El codigo postal manda: estado, municipio y colonia se reemplazan con los suyos
          if (estado != null) {
            final normal = estado.toLowerCase();
            _ctl('estado').text = _estados.firstWhere(
              (e) => e.toLowerCase().contains(normal) || normal.contains(e.toLowerCase()),
              orElse: () => estado,
            );
          }
          if (municipio != null) _ctl('municipio').text = municipio;
          if (_mexico) {
            _ctl('colonia').text = lugares.length == 1 ? lugares.first : '';
          } else if (lugares.length == 1 && _v('municipio').isEmpty) {
            _ctl('municipio').text = lugares.first;
          }
        });
      } on ApiException catch (e) {
        if (mounted) {
          setState(
            () => _avisoCp = e.status == 404
                ? 'No encontramos ese código postal; escriba la dirección a mano.'
                : e.mensaje,
          );
        }
      } catch (_) {
        // Sin conexion: se escribe a mano
      }
    });
  }

  /// Valida solo los campos del paso visible (los demas no estan montados en el formulario).
  bool _pasoValido() {
    final enRevision =
        {
          0: ['curp', 'rfc'],
          1: ['correo', 'usuario'],
        }[_paso] ??
        const <String>[];
    if (enRevision.any((c) => _disponibilidad[c] == 'revisando')) {
      setState(() => _error = 'Espere un momento: estamos revisando que sus datos no estén registrados.');
      return false;
    }
    setState(() {
      _error = null;
      if (_paso == 0) _fechaTocada = true;
    });
    final valido = _form.currentState!.validate() && (_paso != 0 || (_nacimiento != null && _entidad != null));
    if (!valido) setState(() => _error = 'Revise los campos marcados en rojo.');
    return valido;
  }

  void _siguiente() {
    if (_pasoValido()) setState(() => _paso++);
  }

  Future<void> _enviar() async {
    if (!_pasoValido()) return;
    setState(() => _enviando = true);
    final alta = <String, dynamic>{
      'nombre': _v('nombre'),
      if (_v('segundoNombre').isNotEmpty) 'segundoNombre': _v('segundoNombre'),
      'apellidoPaterno': _v('apellidoPaterno'),
      if (_v('apellidoMaterno').isNotEmpty) 'apellidoMaterno': _v('apellidoMaterno'),
      'fechaNacimiento': _nacimiento!.toIso8601String().substring(0, 10),
      'curp': _curpFinal,
      'rfc': _rfcFinal,
      'sexo': _sexo,
      'nacionalidad': _nacionalidad == 'Otra' ? _v('nacionalidadOtra') : _nacionalidad,
      'estadoCivil': _estadoCivil,
      'correoElectronico': _v('correo'),
      'nombreUsuario': _v('usuario'),
      'contrasena': _ctl('contrasena').text,
      'telefonoMovil': _v('telefono'),
      if (_v('telefonoAlt').isNotEmpty) 'telefonoAlternativo': _v('telefonoAlt'),
      'ocupacion': _ocupacion == 'Otra' ? _v('ocupacionOtra') : _ocupacion,
      'empresa': _v('empresa'),
      'ingresoMensual': double.parse(_v('ingreso')),
      'rangoIngreso': double.parse(_rangoIngreso!),
      'domicilio': {
        'calle': _v('calle'),
        'numeroExterior': _v('numExt'),
        if (_v('numInt').isNotEmpty) 'numeroInterior': _v('numInt'),
        'colonia': _v('colonia'),
        'municipio': _v('municipio'),
        'estado': _v('estado'),
        'codigoPostal': _v('cp').toUpperCase(),
        'pais': _paisNombre,
      },
    };
    try {
      final (mensaje, token) = await Dependencias.of(context).servicios.registrar(alta);
      if (!mounted) return;
      Navigator.of(context).pop(RegistroCompletado(alta['nombreUsuario'] as String, mensaje, token));
    } catch (e) {
      setState(() => _error = mensajeDeError(e));
    } finally {
      if (mounted) setState(() => _enviando = false);
    }
  }

  /// Campo de texto validado mientras se escribe: mensaje en rojo hasta cumplir la regla y palomita al cumplirla.
  Widget _campo(
    String campo,
    String etiqueta,
    String? Function(String) regla, {
    String? ayuda,
    bool opcional = false,
    int? max,
    TextInputType? teclado,
    bool oculto = false,
    List<TextInputFormatter>? formato,
    Widget? sufijo,
    String? unico,
  }) {
    return SizedBox(
      width: _ancho,
      child: ValueListenableBuilder<TextEditingValue>(
        valueListenable: _ctl(campo),
        builder: (context, valor, _) {
          final correcto =
              valor.text.isNotEmpty && regla(valor.text) == null && (unico == null || _ocupado(unico) == null);
          final estado = unico == null ? null : _disponibilidad[unico];
          return TextFormField(
            key: Key('campo-$campo'),
            controller: _ctl(campo),
            autovalidateMode: AutovalidateMode.onUserInteraction,
            decoration: InputDecoration(
              labelText: opcional ? '$etiqueta (opcional)' : etiqueta,
              helperText: switch (estado) {
                'revisando' => 'Revisando que no esté registrado…',
                'libre' => 'Disponible',
                _ => ayuda,
              },
              helperMaxLines: 2,
              errorMaxLines: 3,
              counterText: '',
              // Contraseñas: ojo para mostrar u ocultar lo escrito
              suffixIcon: oculto
                  ? IconButton(
                      key: Key('ver-$campo'),
                      tooltip: _visibles.contains(campo) ? 'Ocultar contraseña' : 'Mostrar contraseña',
                      icon: Icon(_visibles.contains(campo) ? Icons.visibility_off_outlined : Icons.visibility_outlined,
                          color: correcto ? Colors.green : null),
                      onPressed: () => setState(() {
                        if (!_visibles.remove(campo)) _visibles.add(campo);
                      }),
                    )
                  : sufijo ?? (correcto ? const Icon(Icons.check_circle, color: Colors.green) : null),
            ),
            maxLength: max,
            keyboardType: teclado,
            obscureText: oculto && !_visibles.contains(campo),
            inputFormatters: formato,
            forceErrorText: unico == null ? null : _ocupado(unico),
            validator: (v) => regla(v ?? ''),
          );
        },
      ),
    );
  }

  /// CURP o RFC: la parte calculada con los datos se muestra fija y la persona solo escribe lo que falta.
  Widget _claveAutomatica(String etiqueta, List<TextInputFormatter> mayusculas) {
    final esCurp = etiqueta == 'CURP';
    final manual = esCurp ? _curpManual : _rfcManual;
    final campoManual = esCurp ? 'curp' : 'rfc';
    final campoFin = esCurp ? 'curpFin' : 'rfcHomoclave';
    final largoFin = esCurp ? 2 : 3;
    return SizedBox(
      width: _anchoCompleto,
      child: ListenableBuilder(
        listenable: Listenable.merge([
          for (final c in ['nombre', 'segundoNombre', 'apellidoPaterno', 'apellidoMaterno', campoFin, campoManual])
            _ctl(c),
        ]),
        builder: (context, _) {
          final base = esCurp ? curpBase(_datosClave) : rfcBase(_datosClave);
          final ayudaFin = esCurp
              ? (_nacimiento != null && _nacimiento!.year >= 2000
                    ? 'Últimos 2: una letra y un número (vienen en su CURP).'
                    : 'Últimos 2: dos números (vienen en su CURP).')
              : 'Homoclave: 3 letras o números que le asignó el SAT.';
          String? regla(String fin) {
            if (base == null) {
              return 'Primero llene nombre, apellidos, fecha de nacimiento, sexo y estado de nacimiento.';
            }
            final error = esCurp ? reglaFinalCurp(fin.toUpperCase(), _nacimiento) : reglaHomoclave(fin.toUpperCase());
            if (error != null) return error;
            final completa = base + fin.toUpperCase();
            final formato = esCurp ? ReglasRegistro.curp(completa) : ReglasRegistro.rfc(completa);
            return formato == null
                ? null
                : 'Con estos datos la $etiqueta no es válida; revíselos o escríbala completa.';
          }

          return Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (!manual)
                Padding(
                  padding: const EdgeInsets.only(left: 4, bottom: 6),
                  child: Text(
                    '$etiqueta (se calcula con sus datos)',
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                ),
              if (manual)
                _campo(
                  campoManual,
                  etiqueta,
                  esCurp ? ReglasRegistro.curp : ReglasRegistro.rfc,
                  max: esCurp ? 18 : 13,
                  formato: mayusculas,
                  unico: campoManual,
                  ayuda: 'Escriba su $etiqueta completo.',
                )
              else
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Container(
                      key: Key('prefijo-$campoManual'),
                      height: 56,
                      padding: const EdgeInsets.symmetric(horizontal: 12),
                      alignment: Alignment.center,
                      decoration: BoxDecoration(
                        color: Theme.of(context).colorScheme.primary.withValues(alpha: 0.1),
                        borderRadius: BorderRadius.circular(14),
                      ),
                      child: Text(
                        base ?? '·' * (esCurp ? 16 : 10),
                        style: const TextStyle(
                          fontFamily: 'monospace',
                          fontWeight: FontWeight.w700,
                          letterSpacing: 1.2,
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: _campo(
                        campoFin,
                        esCurp ? 'Últimos 2' : 'Homoclave',
                        regla,
                        max: largoFin,
                        formato: mayusculas,
                        unico: campoManual,
                        ayuda: base == null ? null : ayudaFin,
                      ),
                    ),
                  ],
                ),
              TextButton(
                onPressed: () => setState(() {
                  if (esCurp) {
                    if (!_curpManual) _ctl('curp').text = _curpFinal;
                    _curpManual = !_curpManual;
                  } else {
                    if (!_rfcManual) _ctl('rfc').text = _rfcFinal;
                    _rfcManual = !_rfcManual;
                  }
                  _revisarClaves();
                }),
                child: Text(
                  manual ? 'Calcular mi $etiqueta automáticamente' : 'Mi $etiqueta es diferente: escribirlo completo',
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  /// Lista desplegable de un catalogo.
  Widget _desplegable(String etiqueta, String? valor, List<(String, String)> opciones, ValueChanged<String> alElegir) {
    return SizedBox(
      width: _ancho,
      child: DropdownButtonFormField<String>(
        key: ValueKey('$etiqueta-${opciones.length}'),
        initialValue: opciones.any((o) => o.$1 == valor) ? valor : null,
        isExpanded: true,
        decoration: InputDecoration(labelText: etiqueta),
        autovalidateMode: AutovalidateMode.onUserInteraction,
        validator: (v) => v == null ? 'Seleccione una opción.' : null,
        items: [
          for (final (v, t) in opciones)
            DropdownMenuItem(
              value: v,
              child: Text(t, overflow: TextOverflow.ellipsis),
            ),
        ],
        onChanged: (v) => setState(() => alElegir(v!)),
      ),
    );
  }

  /// Boton para elegir de una lista larga con buscador (pais, estado, ciudad, colonia).
  Widget _botonLista(String titulo, List<String> opciones, ValueChanged<String> alElegir) => IconButton(
    tooltip: 'Elegir de la lista',
    icon: const Icon(Icons.list_alt),
    onPressed: opciones.isEmpty
        ? null
        : () async {
            final elegido = await _elegirDeLista(titulo, opciones);
            if (elegido != null) setState(() => alElegir(elegido));
          },
  );

  Future<String?> _elegirDeLista(String titulo, List<String> opciones) => showModalBottomSheet<String>(
    context: context,
    isScrollControlled: true,
    showDragHandle: true,
    builder: (context) => _ListaConBuscador(titulo: titulo, opciones: opciones),
  );

  Future<void> _elegirPais() async {
    final paises = _paises;
    if (paises == null) return;
    final nombre = await _elegirDeLista('País', [for (final p in paises) p.$2]);
    if (nombre == null) return;
    final codigo = paises.firstWhere((p) => p.$2 == nombre).$1;
    setState(() {
      _paisCodigo = codigo;
      _paisNombre = nombre;
      _lugaresCp = const [];
      _avisoCp = null;
      for (final c in ['cp', 'estado', 'municipio', 'colonia']) {
        _ctl(c).clear();
      }
    });
    await _cargarEstados();
  }

  Widget _seccion(String titulo, List<Widget> campos) => Padding(
    padding: const EdgeInsets.only(bottom: 20),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(titulo, style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
        const SizedBox(height: 10),
        Wrap(spacing: 16, runSpacing: 12, children: campos),
      ],
    ),
  );

  @override
  Widget build(BuildContext context) {
    final digitos = [FilteringTextInputFormatter.digitsOnly];
    final mayusculas = [
      FilteringTextInputFormatter.allow(RegExp(r'[A-Za-zÑñ&0-9]')),
      TextInputFormatter.withFunction((a, n) => n.copyWith(text: n.text.toUpperCase())),
    ];
    final hoy = DateTime.now();
    final errorFecha = _fechaTocada && _nacimiento == null
        ? 'Seleccione su fecha de nacimiento (18 años cumplidos).'
        : null;

    return Scaffold(
      appBar: AppBar(title: const Text('Crear cuenta')),
      body: SafeArea(
        child: Form(
          key: _form,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              IndicadorPasos(pasos: _etiquetasPasos, actual: _paso),
              const SizedBox(height: 6),
              Text(
                'Paso ${_paso + 1} de ${_titulos.length}',
                style: TextStyle(color: Theme.of(context).colorScheme.onSurfaceVariant),
              ),
              const SizedBox(height: 14),
              [
                _seccion('Datos personales', [
                  _campo('nombre', 'Nombre', ReglasRegistro.nombre(), max: 50, ayuda: 'Solo letras, de 2 a 50.'),
                  _campo(
                    'segundoNombre',
                    'Segundo nombre',
                    ReglasRegistro.nombre(obligatorio: false, maximo: 200),
                    opcional: true,
                    max: 200,
                    ayuda: 'Solo letras, de 2 a 200.',
                  ),
                  _campo(
                    'apellidoPaterno',
                    'Apellido paterno',
                    ReglasRegistro.nombre(minimo: 3, maximo: 62),
                    max: 62,
                    ayuda: 'Solo letras, de 3 a 62.',
                  ),
                  // Obligatorio para nacionalidad mexicana; otras (p. ej. Estados Unidos) pueden no tenerlo
                  _campo(
                    'apellidoMaterno',
                    'Apellido materno',
                    (v) => ReglasRegistro.nombre(obligatorio: _nacionalidad == 'Mexicana', minimo: 3, maximo: 62)(v),
                    opcional: _nacionalidad != 'Mexicana',
                    max: 62,
                    ayuda: 'Solo letras, de 3 a 62.',
                  ),
                  SizedBox(
                    width: _ancho,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        OutlinedButton.icon(
                          icon: Icon(
                            _nacimiento == null ? Icons.cake_outlined : Icons.check_circle,
                            color: _nacimiento == null ? null : Colors.green,
                          ),
                          label: Text(
                            _nacimiento == null
                                ? 'Fecha de nacimiento'
                                : 'Nacimiento: ${_nacimiento!.toIso8601String().substring(0, 10)}',
                          ),
                          onPressed: () async {
                            final elegida = await showDatePicker(
                              context: context,
                              firstDate: DateTime(1900),
                              lastDate: DateTime(hoy.year - 18, hoy.month, hoy.day),
                              initialDate: _nacimiento ?? DateTime(hoy.year - 25),
                            );
                            setState(() {
                              _fechaTocada = true;
                              if (elegida != null) _nacimiento = elegida;
                            });
                            _revisarClaves();
                          },
                        ),
                        if (errorFecha != null)
                          Padding(
                            padding: const EdgeInsets.only(top: 4, left: 12),
                            child: Text(
                              errorFecha,
                              style: TextStyle(color: Theme.of(context).colorScheme.error, fontSize: 12),
                            ),
                          ),
                      ],
                    ),
                  ),
                  _desplegable('Sexo', _sexo, _personales.sexos, (v) {
                    _sexo = v;
                    _revisarClaves();
                  }),
                  _desplegable('Estado de nacimiento', _entidad, entidadesCurp, (v) {
                    _entidad = v;
                    _revisarClaves();
                  }),
                  _claveAutomatica('CURP', mayusculas),
                  _claveAutomatica('RFC', mayusculas),
                  // Catalogo de nacionalidades (casi 200): se elige de una lista con buscador
                  SizedBox(
                    width: _ancho,
                    child: InputDecorator(
                      decoration: const InputDecoration(labelText: 'Nacionalidad', suffixIcon: Icon(Icons.arrow_drop_down)),
                      child: InkWell(
                        key: const Key('campo-nacionalidad'),
                        onTap: () async {
                          final elegida = await _elegirDeLista('Nacionalidad', _personales.nacionalidades);
                          if (elegida != null) setState(() => _nacionalidad = elegida);
                        },
                        child: Text(_nacionalidad),
                      ),
                    ),
                  ),
                  if (_nacionalidad == 'Otra')
                    _campo('nacionalidadOtra', 'Escriba su nacionalidad', ReglasRegistro.nombre(), max: 50),
                  _desplegable('Estado civil', _estadoCivil, _personales.estadosCiviles, (v) => _estadoCivil = v),
                ]),
                _seccion('Acceso y contacto', [
                  _campo(
                    'correo',
                    'Correo electrónico',
                    ReglasRegistro.correo,
                    unico: 'correo',
                    max: 100,
                    teclado: TextInputType.emailAddress,
                    ayuda: 'Le enviaremos un código para confirmarlo.',
                  ),
                  _campo(
                    'usuario',
                    'Nombre de usuario',
                    ReglasRegistro.usuario,
                    unico: 'usuario',
                    max: 50,
                    ayuda: 'De 4 a 50: letras, números, ".", "_" o "-".',
                  ),
                  _campo('contrasena', 'Contraseña', ReglasRegistro.contrasena, max: 100, oculto: true),
                  _campo(
                    'confirmar',
                    'Confirmar contraseña',
                    (v) => v.isEmpty
                        ? 'Confirme su contraseña.'
                        : (v == _ctl('contrasena').text ? null : 'Las contraseñas no coinciden.'),
                    max: 100,
                    oculto: true,
                  ),
                  ValueListenableBuilder<TextEditingValue>(
                    valueListenable: _ctl('contrasena'),
                    builder: (context, valor, _) => SizedBox(
                      width: _anchoCompleto,
                      child: Wrap(
                        spacing: 12,
                        runSpacing: 4,
                        children: [
                          for (final (texto, cumple) in ReglasRegistro.requisitos)
                            Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Icon(
                                  cumple(valor.text) ? Icons.check_circle : Icons.cancel,
                                  size: 16,
                                  color: cumple(valor.text)
                                      ? Colors.green
                                      : (valor.text.isEmpty
                                            ? Theme.of(context).hintColor
                                            : Theme.of(context).colorScheme.error),
                                ),
                                const SizedBox(width: 4),
                                // Flexible: en pantallas angostas el texto largo pasa a otra linea en vez de salirse
                                Flexible(child: Text(texto, style: const TextStyle(fontSize: 12))),
                              ],
                            ),
                        ],
                      ),
                    ),
                  ),
                  _campo(
                    'telefono',
                    'Teléfono móvil',
                    ReglasRegistro.telefono(),
                    max: 10,
                    teclado: TextInputType.phone,
                    formato: digitos,
                    ayuda: '10 dígitos',
                  ),
                  _campo(
                    'telefonoAlt',
                    'Teléfono alternativo',
                    (v) {
                      final error = ReglasRegistro.telefono(obligatorio: false)(v);
                      if (error != null) return error;
                      return v.isNotEmpty && v == _v('telefono') ? 'Debe ser distinto del teléfono móvil.' : null;
                    },
                    opcional: true,
                    max: 10,
                    teclado: TextInputType.phone,
                    formato: digitos,
                  ),
                ]),
                _seccion('Domicilio', [
                  SizedBox(
                    width: _ancho,
                    child: InputDecorator(
                      decoration: InputDecoration(
                        labelText: 'País',
                        suffixIcon: _paises == null ? null : const Icon(Icons.arrow_drop_down),
                      ),
                      child: InkWell(
                        key: const Key('campo-pais'),
                        onTap: _paises == null ? null : _elegirPais,
                        child: Text(_paisNombre),
                      ),
                    ),
                  ),
                  _campo(
                    'cp',
                    'Código postal',
                    (v) => ReglasRegistro.codigoPostal(v.trim(), mexico: _mexico),
                    max: _mexico ? 5 : 10,
                    teclado: _mexico ? TextInputType.number : TextInputType.text,
                    formato: _mexico ? digitos : [FilteringTextInputFormatter.allow(RegExp(r'[A-Za-z0-9 -]'))],
                    ayuda: _mexico
                        ? '5 dígitos: llenamos el estado y las colonias.'
                        : 'Lo usamos para sugerir su ciudad.',
                  ),
                  if (_municipioDelCp != null && !_cambiarUbicacion)
                    SizedBox(
                      width: _anchoCompleto,
                      child: Container(
                        key: const Key('ubicacion-cp'),
                        padding: const EdgeInsets.all(14),
                        decoration: BoxDecoration(
                          color: Theme.of(context).colorScheme.primary.withValues(alpha: 0.1),
                          borderRadius: BorderRadius.circular(16),
                        ),
                        child: Row(
                          children: [
                            Icon(Icons.location_on, color: Theme.of(context).colorScheme.primary),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    'Municipio y estado de su código postal',
                                    style: TextStyle(
                                      fontSize: 12,
                                      color: Theme.of(context).colorScheme.onSurfaceVariant,
                                    ),
                                  ),
                                  Text(
                                    '${_v('municipio')}, ${_v('estado')}',
                                    style: const TextStyle(fontWeight: FontWeight.w700),
                                  ),
                                ],
                              ),
                            ),
                            TextButton(
                              onPressed: () => setState(() => _cambiarUbicacion = true),
                              child: const Text('Cambiar'),
                            ),
                          ],
                        ),
                      ),
                    ),
                  if (_municipioDelCp == null || _cambiarUbicacion)
                    _campo(
                      'estado',
                      _mexico ? 'Estado' : 'Estado o provincia',
                      ReglasRegistro.obligatorio(),
                      max: 100,
                      sufijo: _botonLista('Estado', _estados, (v) {
                        _ctl('estado').text = v;
                        _cargarCiudades(v);
                      }),
                    ),
                  if (_municipioDelCp == null || _cambiarUbicacion)
                    _campo(
                      'municipio',
                      _mexico ? 'Municipio o alcaldía' : 'Ciudad',
                      ReglasRegistro.obligatorio(),
                      max: 100,
                      sufijo: _botonLista(
                        _mexico ? 'Municipio o localidad' : 'Ciudad',
                        _mexico ? _ciudades : {..._lugaresCp, ..._ciudades}.toList(),
                        (v) => _ctl('municipio').text = v,
                      ),
                    ),
                  if (_mexico && _lugaresCp.isNotEmpty && !_coloniaOtra)
                    _desplegable(
                      'Colonia',
                      _lugaresCp.contains(_v('colonia')) ? _v('colonia') : null,
                      [for (final c in _lugaresCp) (c, c), ('__otra__', 'Mi colonia no aparece (escribirla)…')],
                      (v) {
                        if (v == '__otra__') {
                          _coloniaOtra = true;
                          _ctl('colonia').clear();
                        } else {
                          _ctl('colonia').text = v;
                        }
                      },
                    )
                  else
                    _campo('colonia', _mexico ? 'Colonia' : 'Barrio o colonia', ReglasRegistro.obligatorio(), max: 100),
                  _campo('calle', 'Calle', ReglasRegistro.obligatorio(3), max: 100),
                  _campo('numExt', 'Número exterior', ReglasRegistro.obligatorio(), max: 20),
                  _campo('numInt', 'Número interior', (_) => null, opcional: true, max: 20),
                  if (_avisoCp != null)
                    SizedBox(
                      width: _anchoCompleto,
                      child: Aviso(_avisoCp!, tipo: TipoAviso.exito),
                    ),
                ]),
                _seccion('Información laboral', [
                  _desplegable('Ocupación', _ocupacion, [
                    for (final o in _personales.ocupaciones) (o, o),
                  ], (v) => _ocupacion = v),
                  if (_ocupacion == 'Otra')
                    _campo('ocupacionOtra', 'Escriba su ocupación', ReglasRegistro.obligatorio(2), max: 100),
                  _campo('empresa', 'Empresa', ReglasRegistro.obligatorio(2), max: 100),
                  _desplegable('Rango de ingreso mensual', _rangoIngreso, _personales.rangosIngreso, (v) {
                    _rangoIngreso = v;
                    _ctl('ingreso').clear();
                  }),
                  if (_rangoIngreso != null)
                    _campo(
                      'ingreso',
                      '¿Cuánto gana al mes? (MXN)',
                      (v) => ReglasRegistro.ingresoEnRango(v.trim(), _rangoIngreso!),
                      teclado: const TextInputType.numberWithOptions(decimal: true),
                      formato: [FilteringTextInputFormatter.allow(RegExp(r'[\d.]'))],
                      ayuda: ReglasRegistro.textoRango(_rangoIngreso!),
                    ),
                  SizedBox(
                    width: _anchoCompleto,
                    child: Text(
                      'En un mes no podrá depositar a su cuenta más de lo que gana.',
                      style: TextStyle(fontSize: 12, color: Theme.of(context).colorScheme.onSurfaceVariant),
                    ),
                  ),
                ]),
              ][_paso],
              if (_error != null) ...[Aviso(_error!, tipo: TipoAviso.error), const SizedBox(height: 12)],
              Row(
                children: [
                  if (_paso > 0) ...[
                    Expanded(
                      child: OutlinedButton.icon(
                        icon: const Icon(Icons.arrow_back),
                        label: const Text('Anterior'),
                        onPressed: _enviando
                            ? null
                            : () => setState(() {
                                _error = null;
                                _paso--;
                              }),
                      ),
                    ),
                    const SizedBox(width: 12),
                  ],
                  Expanded(
                    child: _paso < _titulos.length - 1
                        ? FilledButton(
                            key: const Key('registro-siguiente'),
                            onPressed: _siguiente,
                            child: const Text('Siguiente'),
                          )
                        : FilledButton(
                            onPressed: _enviando ? null : _enviar,
                            child: Text(_enviando ? 'Creando cuenta…' : 'Crear cuenta'),
                          ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Hoja inferior con una lista larga y un buscador (sin acentos ni mayusculas).
class _ListaConBuscador extends StatefulWidget {
  const _ListaConBuscador({required this.titulo, required this.opciones});

  final String titulo;
  final List<String> opciones;

  @override
  State<_ListaConBuscador> createState() => _ListaConBuscadorState();
}

class _ListaConBuscadorState extends State<_ListaConBuscador> {
  String _filtro = '';

  static String _normal(String t) => t
      .toLowerCase()
      .replaceAll(RegExp('[áàä]'), 'a')
      .replaceAll(RegExp('[éèë]'), 'e')
      .replaceAll(RegExp('[íìï]'), 'i')
      .replaceAll(RegExp('[óòö]'), 'o')
      .replaceAll(RegExp('[úùü]'), 'u');

  @override
  Widget build(BuildContext context) {
    final visibles = widget.opciones.where((o) => _normal(o).contains(_normal(_filtro))).toList();
    return SizedBox(
      height: MediaQuery.of(context).size.height * 0.75,
      child: Padding(
        padding: EdgeInsets.fromLTRB(16, 0, 16, MediaQuery.of(context).viewInsets.bottom),
        child: Column(
          children: [
            Text(widget.titulo, style: Theme.of(context).textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w800)),
            const SizedBox(height: 10),
            TextField(
              autofocus: true,
              decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Buscar…'),
              onChanged: (v) => setState(() => _filtro = v.trim()),
            ),
            const SizedBox(height: 8),
            Expanded(
              child: ListView.builder(
                itemCount: visibles.length,
                itemBuilder: (context, i) =>
                    ListTile(title: Text(visibles[i]), onTap: () => Navigator.of(context).pop(visibles[i])),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
