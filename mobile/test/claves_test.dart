import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_movil/ui/claves.dart';

void main() {
  DatosClave datos(String nombre, String paterno, String materno, DateTime fecha, String sexo, String entidad,
          [String segundo = '']) =>
      DatosClave(
          nombre: nombre,
          segundoNombre: segundo,
          apellidoPaterno: paterno,
          apellidoMaterno: materno,
          fechaNacimiento: fecha,
          sexo: sexo,
          entidad: entidad);

  test('CURP y RFC de un nombre simple', () {
    final d = datos('Juan', 'Pérez', 'López', DateTime(1995, 5, 20), 'M', 'DF');
    expect(curpBase(d), 'PELJ950520HDFRPN');
    expect(rfcBase(d), 'PELJ950520');
  });

  test('Nombre compuesto con María, partículas y Ñ (igual que en la web)', () {
    final d = datos('María', 'de la Cruz', 'Núñez', DateTime(2001, 12, 3), 'F', 'JC', 'Guadalupe');
    expect(curpBase(d), 'CUNG011203MJCRXD');
    expect(rfcBase(d), 'CUNG011203');
  });

  test('José se omite si hay otro nombre; la Ñ interna se vuelve X', () {
    expect(curpBase(datos('José Luis', 'Peña', 'Ibarra', DateTime(1980, 7, 9), 'M', 'NL')), 'PEIL800709HNLXBS');
  });

  test('Palabra altisonante: se cambia la segunda letra por X en la CURP', () {
    expect(curpBase(datos('Alberto', 'Puente', 'Tapia', DateTime(1990, 1, 1), 'M', 'DF'))!.substring(0, 4), 'PXTA');
  });

  test('Faltan datos: no se calcula', () {
    expect(curpBase(const DatosClave(
        nombre: 'Ana', apellidoPaterno: '', apellidoMaterno: 'Ruiz', fechaNacimiento: null, sexo: 'F', entidad: 'DF')), isNull);
  });

  test('Lo que completa la persona', () {
    expect(reglaFinalCurp('0', DateTime(1995)), 'Faltan 1 caracteres: los 2 últimos de su CURP.');
    expect(reglaFinalCurp('A1', DateTime(1995)), 'Si nació antes del 2000, el penúltimo es un número.');
    expect(reglaFinalCurp('A1', DateTime(2003)), isNull);
    expect(reglaHomoclave('AB'), 'Faltan 1 caracteres de la homoclave.');
    expect(reglaHomoclave('AB3'), isNull);
  });
}
