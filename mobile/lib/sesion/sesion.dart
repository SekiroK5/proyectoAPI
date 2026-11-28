import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../api/api_cliente.dart';
import '../api/modelos.dart';
import '../api/servicios.dart';

/// Sesion del usuario. El token de acceso dura 5 minutos; 60 s antes de vencer se avisa para seguir
/// conectado (se renueva con el token de renovacion, que rota en cada uso). Si el usuario no responde, se
/// cierra por inactividad. Los tokens se guardan en el almacenamiento seguro del dispositivo (Keystore).
class Sesion extends ChangeNotifier {
  Sesion(this.servicios, {FlutterSecureStorage? almacen}) : _almacen = almacen ?? const FlutterSecureStorage() {
    servicios.api.alPerderSesion = () => _limpiar('Su sesión terminó. Inicie sesión de nuevo.');
    servicios.api.alRenovar = (datos) => _guardarRenovacion(TokenRespuesta.fromJson(datos));
  }

  static const _clave = 'pagora.sesion';
  static const _avisoAntes = Duration(seconds: 60);

  final Servicios servicios;
  final FlutterSecureStorage _almacen;
  Timer? _temporizadorAviso;
  Timer? _temporizadorFin;

  String? nombreUsuario;
  String? numeroCuenta;
  DateTime? _expira;

  /// Mensaje para la pantalla de inicio de sesion cuando la sesion se cerro sola.
  String? aviso;
  bool cargando = true;

  /// true durante los 60 s previos al vencimiento: la app muestra el aviso "Seguir conectado".
  final porVencer = ValueNotifier<bool>(false);

  bool get activa => servicios.api.token != null;

  DateTime? get expira => _expira;

  /// Recupera la sesion guardada; si el acceso vencio pero la renovacion sigue vigente, la renueva.
  Future<void> cargar() async {
    try {
      final texto = await _almacen.read(key: _clave);
      if (texto != null) {
        final datos = jsonDecode(texto) as Map<String, dynamic>;
        final expira = DateTime.parse(datos['expira'] as String);
        final renovacionExpira = DateTime.tryParse(datos['renovacionExpira'] as String? ?? '');
        final renovacion = datos['renovacion'] as String?;
        if (expira.isAfter(DateTime.now())) {
          _aplicar(datos['token'] as String, renovacion, datos['usuario'] as String, datos['cuenta'] as String, expira);
        } else if (renovacion != null && renovacionExpira != null && renovacionExpira.isAfter(DateTime.now())) {
          servicios.api.tokenRenovacion = renovacion;
          nombreUsuario = datos['usuario'] as String;
          numeroCuenta = datos['cuenta'] as String;
          if (!await servicios.api.renovarSesion()) await _limpiar(null);
        } else {
          await _almacen.delete(key: _clave);
        }
      }
    } catch (_) {
      // Almacenamiento no disponible o dato corrupto: se inicia sin sesion
    }
    cargando = false;
    notifyListeners();
  }

  Future<void> iniciar(TokenRespuesta token) async {
    aviso = null;
    await _guardarRenovacion(token);
  }

  /// Boton "Seguir conectado" del aviso.
  Future<void> seguirConectado() async {
    if (!await servicios.api.renovarSesion()) {
      await _limpiar('Su sesión terminó. Inicie sesión de nuevo.');
    }
  }

  Future<void> cerrar() async {
    try {
      // Revoca el token de acceso y la sesion de renovacion en el servidor
      await servicios.cerrarSesion();
    } on ApiException {
      // Aunque el servidor no responda, la sesion local se cierra
    }
    await _limpiar(null);
  }

  Future<void> _guardarRenovacion(TokenRespuesta token) async {
    final ahora = DateTime.now();
    final expira = ahora.add(Duration(seconds: token.expiraEnSegundos));
    _aplicar(token.tokenAcceso, token.tokenRenovacion, token.nombreUsuario, token.numeroCuenta, expira);
    try {
      await _almacen.write(
        key: _clave,
        value: jsonEncode({
          'token': token.tokenAcceso,
          'renovacion': token.tokenRenovacion,
          'renovacionExpira': ahora.add(Duration(seconds: token.renovacionExpiraEnSegundos)).toIso8601String(),
          'usuario': token.nombreUsuario,
          'cuenta': token.numeroCuenta,
          'expira': expira.toIso8601String(),
        }),
      );
    } catch (_) {
      // Sin almacenamiento seguro la sesion dura mientras la app este abierta
    }
    notifyListeners();
  }

  void _aplicar(String token, String? renovacion, String usuario, String cuenta, DateTime expira) {
    servicios.api.token = token;
    servicios.api.tokenRenovacion = renovacion;
    nombreUsuario = usuario;
    numeroCuenta = cuenta;
    _expira = expira;
    porVencer.value = false;
    _temporizadorAviso?.cancel();
    _temporizadorFin?.cancel();
    final restante = expira.difference(DateTime.now());
    final hastaAviso = restante - _avisoAntes;
    _temporizadorAviso = Timer(hastaAviso.isNegative ? Duration.zero : hastaAviso, () => porVencer.value = true);
    _temporizadorFin = Timer(restante.isNegative ? Duration.zero : restante,
        () => _limpiar('Su sesión se cerró por inactividad. Inicie sesión de nuevo.'));
  }

  Future<void> _limpiar(String? mensaje) async {
    _temporizadorAviso?.cancel();
    _temporizadorFin?.cancel();
    porVencer.value = false;
    servicios.api.token = null;
    servicios.api.tokenRenovacion = null;
    nombreUsuario = null;
    numeroCuenta = null;
    _expira = null;
    aviso = mensaje;
    try {
      await _almacen.delete(key: _clave);
    } catch (_) {
      // Nada que borrar si el almacenamiento no esta disponible
    }
    notifyListeners();
  }

  @override
  void dispose() {
    _temporizadorAviso?.cancel();
    _temporizadorFin?.cancel();
    porVencer.dispose();
    super.dispose();
  }
}
