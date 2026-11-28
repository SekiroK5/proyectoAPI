import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_movil/api/api_cliente.dart';
import 'package:gestopago_movil/api/servicios.dart';
import 'package:gestopago_movil/pantallas/registro.dart';
import 'package:gestopago_movil/sesion/sesion.dart';
import 'package:gestopago_movil/ui/dependencias.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

http.Response _json(Object datos) => http.Response(jsonEncode({'codigo': 0, 'mensaje': 'ok', 'datos': datos}), 200,
    headers: {'content-type': 'application/json; charset=utf-8'});

/// API simulada: catalogos y el codigo postal 37160 (Leon, Guanajuato) como lo responde el catalogo SEPOMEX.
MockClient _api() => MockClient((r) async {
      switch (r.url.path) {
        case '/api/v1/catalogos/paises':
          return _json([
            {'codigo': 'MX', 'nombre': 'México'},
          ]);
        case '/api/v1/catalogos/estados':
          return _json(['Guanajuato', 'Jalisco']);
        case '/api/v1/catalogos/ciudades':
          return _json(['León', 'Silao']);
        case '/api/v1/catalogos/codigo-postal':
          return _json({
            'pais': 'MX',
            'codigoPostal': '37160',
            'estado': 'Guanajuato',
            'municipio': 'León',
            'ciudad': 'León de los Aldama',
            'lugares': ['Arbide', 'Bellavista', 'El Coecillo', 'Obregón'],
          });
        default:
          return http.Response('{}', 404);
      }
    });

Future<void> _abrir(WidgetTester tester, int paso) async {
  tester.view.physicalSize = const Size(1080, 2400);
  tester.view.devicePixelRatio = 3;
  addTearDown(tester.view.reset);
  final sesion = Sesion(Servicios(ApiCliente(baseUrl: 'http://api', cliente: _api())));
  await tester.pumpWidget(Dependencias(
    sesion: sesion,
    child: MaterialApp(home: PantallaRegistro(pasoInicial: paso)),
  ));
  await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 50)));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('codigo postal: llena municipio y estado, y las colonias se eligen de una lista', (tester) async {
    await _abrir(tester, 2);

    await tester.enterText(find.byKey(const Key('campo-cp')), '37160');
    // La busqueda espera 400 ms despues de la ultima tecla y luego llama a la API
    await tester.pump(const Duration(milliseconds: 450));
    await tester.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 100)));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('ubicacion-cp')), findsOneWidget);
    expect(find.text('León, Guanajuato'), findsOneWidget);
    expect(find.text('Este código postal tiene 4 colonias: elija la suya.'), findsOneWidget);

    // Colonia: lista con las 4 del codigo postal y la opcion de escribirla
    await tester.tap(find.text('Colonia'));
    await tester.pumpAndSettle();
    expect(find.text('Bellavista'), findsWidgets);
    expect(find.text('Mi colonia no aparece (escribirla)…'), findsWidgets);
    await tester.tap(find.text('Bellavista').last);
    await tester.pumpAndSettle();

    // Cambiar: estado y municipio editables (municipio con el valor del codigo postal)
    await tester.tap(find.text('Cambiar'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('ubicacion-cp')), findsNothing);
    expect(find.widgetWithText(TextFormField, 'León'), findsOneWidget);
  });

  testWidgets('ingreso: primero el rango y despues cuanto gana, dentro del rango', (tester) async {
    await _abrir(tester, 3);

    expect(find.text('¿Cuánto gana al mes? (MXN)'), findsNothing);
    await tester.tap(find.text('Rango de ingreso mensual'));
    await tester.pumpAndSettle();
    await tester.tap(find.text(r'$20,001 a $30,000').last);
    await tester.pumpAndSettle();

    expect(find.text('¿Cuánto gana al mes? (MXN)'), findsOneWidget);
    await tester.enterText(find.byKey(const Key('campo-ingreso')), '15000');
    await tester.pumpAndSettle();
    expect(find.text(r'Según el rango que eligió, no puede ser menos de $20,001.'), findsOneWidget);
  });

  testWidgets('contrasena: el ojo muestra y oculta lo escrito', (tester) async {
    await _abrir(tester, 1);

    EditableText texto() => tester.widget<EditableText>(
        find.descendant(of: find.byKey(const Key('campo-contrasena')), matching: find.byType(EditableText)));
    expect(texto().obscureText, isTrue);
    await tester.tap(find.byKey(const Key('ver-contrasena')));
    await tester.pumpAndSettle();
    expect(texto().obscureText, isFalse);
  });
}
