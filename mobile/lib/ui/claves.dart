/// Calculo de la parte automatica de la CURP (16 de 18 caracteres) y del RFC de persona fisica (10 de 13),
/// con las reglas de RENAPO y del SAT. Lo que no se puede deducir lo completa la persona:
/// - CURP: los 2 ultimos (diferenciador de homonimia y digito verificador).
/// - RFC: la homoclave de 3 caracteres que asigna el SAT.
/// La web usa exactamente el mismo algoritmo (web/src/registro/claves.ts).
library;

/// Entidades federativas de la CURP: (clave, nombre).
const entidadesCurp = <(String, String)>[
  ('AS', 'Aguascalientes'), ('BC', 'Baja California'), ('BS', 'Baja California Sur'), ('CC', 'Campeche'),
  ('CL', 'Coahuila'), ('CM', 'Colima'), ('CS', 'Chiapas'), ('CH', 'Chihuahua'), ('DF', 'Ciudad de México'),
  ('DG', 'Durango'), ('GT', 'Guanajuato'), ('GR', 'Guerrero'), ('HG', 'Hidalgo'), ('JC', 'Jalisco'),
  ('MC', 'Estado de México'), ('MN', 'Michoacán'), ('MS', 'Morelos'), ('NT', 'Nayarit'), ('NL', 'Nuevo León'),
  ('OC', 'Oaxaca'), ('PL', 'Puebla'), ('QT', 'Querétaro'), ('QR', 'Quintana Roo'), ('SP', 'San Luis Potosí'),
  ('SL', 'Sinaloa'), ('SR', 'Sonora'), ('TC', 'Tabasco'), ('TS', 'Tamaulipas'), ('TL', 'Tlaxcala'),
  ('VZ', 'Veracruz'), ('YN', 'Yucatán'), ('ZS', 'Zacatecas'), ('NE', 'Nacido en el extranjero'),
];

const _particulas = {'DA', 'DAS', 'DE', 'DEL', 'DER', 'DI', 'DIE', 'DD', 'EL', 'LA', 'LOS', 'LAS', 'LE', 'LES', 'MAC', 'MC', 'VAN', 'VON', 'Y'};
const _nombresComunes = {'MARIA', 'MA', 'M', 'JOSE', 'J'};
const _altisonantes = {
  'BACA', 'BAKA', 'BUEI', 'BUEY', 'CACA', 'CACO', 'CAGA', 'CAGO', 'CAKA', 'CAKO', 'COGE', 'COGI', 'COJA', 'COJE', 'COJI', 'COJO',
  'COLA', 'CULO', 'FALO', 'FETO', 'GETA', 'GUEI', 'GUEY', 'JETA', 'JOTO', 'KACA', 'KACO', 'KAGA', 'KAGO', 'KAKA', 'KAKO', 'KOGE',
  'KOGI', 'KOJA', 'KOJE', 'KOJI', 'KOJO', 'KOLA', 'KULO', 'LILO', 'LOCA', 'LOCO', 'LOKA', 'LOKO', 'MAME', 'MAMO', 'MEAR', 'MEAS',
  'MEON', 'MIAR', 'MION', 'MOCO', 'MOKO', 'MULA', 'MULO', 'NACA', 'NACO', 'PEDA', 'PEDO', 'PENE', 'PIPI', 'PITO', 'POPO', 'PUTA',
  'PUTO', 'QULO', 'RATA', 'ROBA', 'ROBE', 'ROBO', 'RUIN', 'SENO', 'TETA', 'VACA', 'VAGA', 'VAGO', 'VAKA', 'VUEI', 'VUEY', 'WUEI', 'WUEY',
};
const _vocales = 'AEIOU';
const _sinAcento = {'Á': 'A', 'É': 'E', 'Í': 'I', 'Ó': 'O', 'Ú': 'U', 'Ü': 'U', 'À': 'A', 'È': 'E', 'Ì': 'I', 'Ò': 'O', 'Ù': 'U'};

/// Datos con los que se calculan las claves.
class DatosClave {
  const DatosClave({
    required this.nombre,
    this.segundoNombre = '',
    required this.apellidoPaterno,
    required this.apellidoMaterno,
    required this.fechaNacimiento,
    required this.sexo,
    required this.entidad,
  });

  final String nombre;
  final String segundoNombre;
  final String apellidoPaterno;
  final String apellidoMaterno;
  final DateTime? fechaNacimiento;

  /// M = Masculino, F = Femenino, O = Otro (en la CURP: H, M o X).
  final String sexo;

  /// Clave de la entidad de nacimiento (AS, BC, ... o NE).
  final String? entidad;
}

String _normalizar(String texto) {
  final b = StringBuffer();
  for (final c in texto.toUpperCase().split('')) {
    b.write(_sinAcento[c] ?? c);
  }
  return b.toString().replaceAll(RegExp(r'[^A-ZÑ ]'), ' ').replaceAll(RegExp(r'\s+'), ' ').trim();
}

/// Palabras sin particulas ("de", "la", "del"...); si todas lo son, se dejan como estaban.
List<String> _palabras(String texto) {
  final todas = _normalizar(texto).split(' ').where((p) => p.isNotEmpty).toList();
  final utiles = todas.where((p) => !_particulas.contains(p)).toList();
  return utiles.isNotEmpty ? utiles : todas;
}

/// En nombres compuestos se omite Jose o Maria (J., MA., M.) si hay otro nombre.
String _nombreUsado(String nombre, String segundo) {
  final ps = _palabras('$nombre $segundo');
  if (ps.isEmpty) return '';
  return ps.length > 1 && _nombresComunes.contains(ps.first) ? ps[1] : ps.first;
}

String _vocalInterna(String palabra) {
  for (final c in palabra.substring(1).split('')) {
    if (_vocales.contains(c)) return c;
  }
  return 'X';
}

String _consonanteInterna(String palabra) {
  for (final c in palabra.substring(1).split('')) {
    if (!_vocales.contains(c)) return c == 'Ñ' ? 'X' : c;
  }
  return 'X';
}

String _sinEnie(String letra) => letra == 'Ñ' ? 'X' : letra;

String _fechaCorta(DateTime f) =>
    '${(f.year % 100).toString().padLeft(2, '0')}${f.month.toString().padLeft(2, '0')}${f.day.toString().padLeft(2, '0')}';

/// Los 16 primeros caracteres de la CURP, o null si faltan datos.
String? curpBase(DatosClave d) {
  final paternos = _palabras(d.apellidoPaterno);
  final nombre = _nombreUsado(d.nombre, d.segundoNombre);
  if (paternos.isEmpty || nombre.isEmpty || d.fechaNacimiento == null || d.entidad == null) return null;
  final paterno = paternos.first;
  final maternos = _palabras(d.apellidoMaterno);
  final materno = maternos.isEmpty ? '' : maternos.first;
  var letras = _sinEnie(paterno[0]) + _vocalInterna(paterno) + (materno.isEmpty ? 'X' : _sinEnie(materno[0])) + _sinEnie(nombre[0]);
  if (_altisonantes.contains(letras)) letras = '${letras[0]}X${letras.substring(2)}';
  final sexo = switch (d.sexo) { 'F' => 'M', 'M' => 'H', _ => 'X' };
  final consonantes =
      _consonanteInterna(paterno) + (materno.isEmpty ? 'X' : _consonanteInterna(materno)) + _consonanteInterna(nombre);
  return letras + _fechaCorta(d.fechaNacimiento!) + sexo + d.entidad! + consonantes;
}

/// Los 10 primeros caracteres del RFC de persona fisica, o null si faltan datos.
String? rfcBase(DatosClave d) {
  final paternos = _palabras(d.apellidoPaterno);
  final nombre = _nombreUsado(d.nombre, d.segundoNombre);
  if (paternos.isEmpty || nombre.isEmpty || d.fechaNacimiento == null) return null;
  final paterno = paternos.first;
  final maternos = _palabras(d.apellidoMaterno);
  final materno = maternos.isEmpty ? '' : maternos.first;
  var letras = materno.isNotEmpty
      ? paterno[0] + _vocalInterna(paterno) + materno[0] + nombre[0]
      // Sin apellido materno: dos letras del paterno y dos del nombre
      : (paterno.length >= 2 ? paterno.substring(0, 2) : '${paterno}X') + (nombre.length >= 2 ? nombre.substring(0, 2) : '${nombre}X');
  if (_altisonantes.contains(letras.replaceAll('Ñ', 'X'))) letras = '${letras.substring(0, 3)}X';
  return letras + _fechaCorta(d.fechaNacimiento!);
}

/// Penultimo de la CURP: numero si nacio antes del 2000 y letra desde el 2000; el ultimo siempre es numero.
String? reglaFinalCurp(String fin, DateTime? nacimiento) {
  if (fin.length < 2) return 'Faltan ${2 - fin.length} caracteres: los 2 últimos de su CURP.';
  final desde2000 = nacimiento != null && nacimiento.year >= 2000;
  final penultimo = fin[0];
  if (desde2000 ? !RegExp(r'^[A-Z]$').hasMatch(penultimo) : !RegExp(r'^\d$').hasMatch(penultimo)) {
    return desde2000 ? 'Si nació desde el 2000, el penúltimo es una letra.' : 'Si nació antes del 2000, el penúltimo es un número.';
  }
  return RegExp(r'^\d$').hasMatch(fin[1]) ? null : 'El último carácter de la CURP es un número.';
}

String? reglaHomoclave(String homoclave) {
  if (homoclave.length < 3) return 'Faltan ${3 - homoclave.length} caracteres de la homoclave.';
  return RegExp(r'^[A-Z0-9]{3}$').hasMatch(homoclave) ? null : 'La homoclave son 3 letras o números.';
}
