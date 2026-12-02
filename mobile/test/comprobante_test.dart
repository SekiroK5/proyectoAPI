import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_movil/api/api_cliente.dart';
import 'package:gestopago_movil/api/modelos.dart';
import 'package:gestopago_movil/api/servicios.dart';
import 'package:gestopago_movil/sesion/sesion.dart';
import 'package:gestopago_movil/ui/comprobante.dart';
import 'package:gestopago_movil/ui/dependencias.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

/// Respuesta de /api/v1/transaccion/comprobante para un pago rechazado, como la arma la API.
final _comprobante = {
  'titulo': 'Pago rechazado',
  'estatus': 'RECHAZADA',
  'monto': 450.0,
  'importe': r'$450.00',
  'servicio': 'CFE',
  'producto': 'Pago de luz',
  'fecha': '1 de diciembre de 2026, 10:42',
  'motivo': 'El proveedor rechazó la operación. No se realizó ningún cargo.',
  'importeDevuelto': true,
  'filas': [
    {'etiqueta': 'Servicio', 'valor': 'CFE'},
    {'etiqueta': 'Cuenta de cargo', 'valor': '•••• 5678'},
    {'etiqueta': 'Código de rechazo', 'valor': '-1'},
  ],
  'leyenda': 'Verifique que su recibo no esté vencido.',
  'upc': 'UPC123',
  'html': '<html></html>',
  'nombreArchivo': 'comprobante-UPC123.html',
};

void main() {
  testWidgets('pago rechazado: el comprobante es el del correo, con motivo, codigo -1 y leyenda', (tester) async {
    final api = MockClient((r) async => r.url.path == '/api/v1/transaccion/comprobante'
        ? http.Response(jsonEncode({'codigo': 0, 'mensaje': 'ok', 'datos': _comprobante}), 200,
            headers: {'content-type': 'application/json; charset=utf-8'})
        : http.Response('{}', 404));
    final sesion = Sesion(Servicios(ApiCliente(baseUrl: 'http://api', cliente: api)));
    final tx = Transaccion.fromJson({'id': 9, 'upc': 'UPC123', 'estatus': 'RECHAZADA', 'idServicio': 1, 'monto': 450});

    await tester.pumpWidget(Dependencias(
      sesion: sesion,
      child: MaterialApp(home: Scaffold(body: SingleChildScrollView(child: ComprobantePago(tx: tx)))),
    ));
    await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('comprobante')), findsOneWidget);
    expect(find.text('COMPROBANTE DE PAGO'), findsOneWidget);
    expect(find.textContaining('El importe se devolvió a tu cuenta.'), findsOneWidget);
    expect(find.text('Código de rechazo'), findsOneWidget);
    expect(find.text('-1'), findsOneWidget);
    expect(find.text('Verifique que su recibo no esté vencido.'), findsOneWidget);
    expect(find.byKey(const Key('descargar-comprobante')), findsOneWidget);
  });
}
