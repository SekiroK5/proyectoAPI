import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_movil/pantallas/registro.dart';

void main() {
  test('nombre: en rojo desde la primera letra hasta cumplir 2 letras', () {
    final regla = ReglasRegistro.nombre();
    expect(regla('N'), 'Mínimo 2 letras.');
    expect(regla('No3'), 'Solo letras y espacios, sin números ni símbolos.');
    expect(regla('Noé'), isNull);
    expect(regla(''), 'Obligatorio.');
    expect(ReglasRegistro.nombre(obligatorio: false)(''), isNull);
  });

  test('segundo nombre de 2 a 200 y apellidos de 3 a 62, sin caracteres raros', () {
    final segundo = ReglasRegistro.nombre(obligatorio: false, maximo: 200);
    final apellido = ReglasRegistro.nombre(minimo: 3, maximo: 62);
    expect(segundo('A'), 'Mínimo 2 letras.');
    expect(segundo('a' * 200), isNull);
    expect(segundo('a' * 201), 'Máximo 200 letras.');
    expect(apellido('Li'), 'Mínimo 3 letras.');
    expect(apellido('Núñez'), isNull);
    expect(apellido('a' * 63), 'Máximo 62 letras.');
    expect(apellido('Pérez😀'), 'Solo letras y espacios, sin números ni símbolos.');
    expect(apellido('Пушкин'), 'Solo letras y espacios, sin números ni símbolos.');
  });

  test('CURP, RFC y teléfono dicen cuánto falta', () {
    expect(ReglasRegistro.curp('PELJ'), 'Faltan 14 caracteres (son 18).');
    expect(ReglasRegistro.curp('PELJ950520HDFRRN01'), isNull);
    expect(ReglasRegistro.rfc('PELJ95'), 'Faltan 6 caracteres (son 12 o 13).');
    expect(ReglasRegistro.telefono()('55'), 'Faltan 8 dígitos (son 10).');
    expect(ReglasRegistro.telefono()('0000000000'), 'No puede ser solo ceros.');
  });

  test('código postal: 5 dígitos en México y formato general en otros países', () {
    expect(ReglasRegistro.codigoPostal('060', mexico: true), 'En México son 5 dígitos (lleva 3).');
    expect(ReglasRegistro.codigoPostal('06000', mexico: true), isNull);
    expect(ReglasRegistro.codigoPostal('SW1A 1AA', mexico: false), isNull);
    expect(ReglasRegistro.codigoPostal('<b>', mexico: false), 'De 3 a 10 letras o números.');
  });

  test('contraseña: lista lo que falta', () {
    expect(ReglasRegistro.contrasena('abc'), contains('una mayúscula'));
    expect(ReglasRegistro.contrasena('Segura#2026'), contains('de 12 a 100 caracteres'));
    expect(ReglasRegistro.contrasena('Segura#20261'), isNull);
  });

  test('ingreso real dentro del rango elegido', () {
    expect(ReglasRegistro.ingresoEnRango('25000', '30000.00'), isNull);
    expect(ReglasRegistro.ingresoEnRango('15000', '30000.00'), r'Según el rango que eligió, no puede ser menos de $20,001.');
    expect(ReglasRegistro.ingresoEnRango('35000', '30000.00'), r'Según el rango que eligió, no puede ser más de $30,000.');
    expect(ReglasRegistro.ingresoEnRango('', '30000.00'), 'Escriba cuánto gana al mes.');
    expect(ReglasRegistro.ingresoEnRango('250000', '1000000.00'), isNull);
    expect(ReglasRegistro.textoRango('10000.00'), r'Entre $1 y $10,000.');
  });
}
