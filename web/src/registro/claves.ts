/**
 * Cálculo de la parte "automática" de la CURP (16 de 18 caracteres) y del RFC de persona física (10 de 13),
 * con las reglas de RENAPO y del SAT. Lo que no se puede deducir lo completa la persona:
 * - CURP: los 2 últimos (diferenciador de homonimia y dígito verificador).
 * - RFC: la homoclave de 3 caracteres que asigna el SAT.
 * La app móvil usa exactamente el mismo algoritmo (lib/ui/claves.dart).
 */

export interface DatosClave {
  nombre: string
  segundoNombre?: string
  apellidoPaterno: string
  apellidoMaterno: string
  /** AAAA-MM-DD */
  fechaNacimiento: string
  /** M = Masculino, F = Femenino, O = Otro (en la CURP: H, M o X) */
  sexo: string
  /** Clave de la entidad de nacimiento (AS, BC, ... o NE si nació en el extranjero) */
  entidad: string
}

/** Entidades federativas de la CURP. */
export const ENTIDADES: { clave: string; nombre: string }[] = [
  { clave: 'AS', nombre: 'Aguascalientes' }, { clave: 'BC', nombre: 'Baja California' }, { clave: 'BS', nombre: 'Baja California Sur' },
  { clave: 'CC', nombre: 'Campeche' }, { clave: 'CL', nombre: 'Coahuila' }, { clave: 'CM', nombre: 'Colima' },
  { clave: 'CS', nombre: 'Chiapas' }, { clave: 'CH', nombre: 'Chihuahua' }, { clave: 'DF', nombre: 'Ciudad de México' },
  { clave: 'DG', nombre: 'Durango' }, { clave: 'GT', nombre: 'Guanajuato' }, { clave: 'GR', nombre: 'Guerrero' },
  { clave: 'HG', nombre: 'Hidalgo' }, { clave: 'JC', nombre: 'Jalisco' }, { clave: 'MC', nombre: 'Estado de México' },
  { clave: 'MN', nombre: 'Michoacán' }, { clave: 'MS', nombre: 'Morelos' }, { clave: 'NT', nombre: 'Nayarit' },
  { clave: 'NL', nombre: 'Nuevo León' }, { clave: 'OC', nombre: 'Oaxaca' }, { clave: 'PL', nombre: 'Puebla' },
  { clave: 'QT', nombre: 'Querétaro' }, { clave: 'QR', nombre: 'Quintana Roo' }, { clave: 'SP', nombre: 'San Luis Potosí' },
  { clave: 'SL', nombre: 'Sinaloa' }, { clave: 'SR', nombre: 'Sonora' }, { clave: 'TC', nombre: 'Tabasco' },
  { clave: 'TS', nombre: 'Tamaulipas' }, { clave: 'TL', nombre: 'Tlaxcala' }, { clave: 'VZ', nombre: 'Veracruz' },
  { clave: 'YN', nombre: 'Yucatán' }, { clave: 'ZS', nombre: 'Zacatecas' }, { clave: 'NE', nombre: 'Nacido en el extranjero' },
]

const PARTICULAS = new Set(['DA', 'DAS', 'DE', 'DEL', 'DER', 'DI', 'DIE', 'DD', 'EL', 'LA', 'LOS', 'LAS', 'LE', 'LES', 'MAC', 'MC', 'VAN', 'VON', 'Y'])
const NOMBRES_COMUNES = new Set(['MARIA', 'MA', 'M', 'JOSE', 'J'])
const ALTISONANTES = new Set([
  'BACA', 'BAKA', 'BUEI', 'BUEY', 'CACA', 'CACO', 'CAGA', 'CAGO', 'CAKA', 'CAKO', 'COGE', 'COGI', 'COJA', 'COJE', 'COJI', 'COJO',
  'COLA', 'CULO', 'FALO', 'FETO', 'GETA', 'GUEI', 'GUEY', 'JETA', 'JOTO', 'KACA', 'KACO', 'KAGA', 'KAGO', 'KAKA', 'KAKO', 'KOGE',
  'KOGI', 'KOJA', 'KOJE', 'KOJI', 'KOJO', 'KOLA', 'KULO', 'LILO', 'LOCA', 'LOCO', 'LOKA', 'LOKO', 'MAME', 'MAMO', 'MEAR', 'MEAS',
  'MEON', 'MIAR', 'MION', 'MOCO', 'MOKO', 'MULA', 'MULO', 'NACA', 'NACO', 'PEDA', 'PEDO', 'PENE', 'PIPI', 'PITO', 'POPO', 'PUTA',
  'PUTO', 'QULO', 'RATA', 'ROBA', 'ROBE', 'ROBO', 'RUIN', 'SENO', 'TETA', 'VACA', 'VAGA', 'VAGO', 'VAKA', 'VUEI', 'VUEY', 'WUEI', 'WUEY',
])
const VOCALES = 'AEIOU'

/** Mayúsculas, sin acentos ni diéresis (la Ñ se conserva) y solo letras y espacios. */
function normalizar(texto: string): string {
  return texto
    .toUpperCase()
    .replace(/Ñ/g, '\u0000')
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/\u0000/g, 'Ñ')
    .replace(/[^A-ZÑ ]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
}

/** Palabras sin partículas ("de", "la", "del"...); si todas lo son, se dejan como estaban. */
function palabras(texto: string): string[] {
  const todas = normalizar(texto).split(' ').filter(Boolean)
  const utiles = todas.filter((p) => !PARTICULAS.has(p))
  return utiles.length ? utiles : todas
}

/** Nombre que se usa: en nombres compuestos se omite José o María (J., MA., M.) si hay otro nombre. */
function nombreUsado(nombre: string, segundo = ''): string {
  const ps = palabras(`${nombre} ${segundo}`)
  return ps.length > 1 && NOMBRES_COMUNES.has(ps[0]) ? ps[1] : (ps[0] ?? '')
}

function vocalInterna(palabra: string): string {
  return [...palabra.slice(1)].find((c) => VOCALES.includes(c)) ?? 'X'
}

function consonanteInterna(palabra: string): string {
  const c = [...palabra.slice(1)].find((l) => !VOCALES.includes(l))
  return !c || c === 'Ñ' ? 'X' : c
}

function sinÑ(letra: string): string {
  return letra === 'Ñ' ? 'X' : letra
}

/** true si hay datos suficientes para calcular las claves. */
function completos(d: DatosClave): boolean {
  return !!(palabras(d.apellidoPaterno)[0] && nombreUsado(d.nombre, d.segundoNombre) && /^\d{4}-\d{2}-\d{2}$/.test(d.fechaNacimiento))
}

function fechaCorta(fecha: string): string {
  return fecha.slice(2, 4) + fecha.slice(5, 7) + fecha.slice(8, 10)
}

/** Los 16 primeros caracteres de la CURP, o null si faltan datos (incluye sexo y entidad). */
export function curpBase(d: DatosClave): string | null {
  if (!completos(d) || !d.entidad || !d.sexo) return null
  const paterno = palabras(d.apellidoPaterno)[0]
  const materno = palabras(d.apellidoMaterno)[0] ?? ''
  const nombre = nombreUsado(d.nombre, d.segundoNombre)
  let letras = sinÑ(paterno[0]) + vocalInterna(paterno) + (materno ? sinÑ(materno[0]) : 'X') + sinÑ(nombre[0])
  if (ALTISONANTES.has(letras)) letras = letras[0] + 'X' + letras.slice(2)
  const sexo = d.sexo === 'F' ? 'M' : d.sexo === 'M' ? 'H' : 'X'
  const consonantes = consonanteInterna(paterno) + (materno ? consonanteInterna(materno) : 'X') + consonanteInterna(nombre)
  return letras + fechaCorta(d.fechaNacimiento) + sexo + d.entidad + consonantes
}

/** Los 10 primeros caracteres del RFC de persona física, o null si faltan datos. */
export function rfcBase(d: DatosClave): string | null {
  if (!completos(d)) return null
  const paterno = palabras(d.apellidoPaterno)[0]
  const materno = palabras(d.apellidoMaterno)[0] ?? ''
  const nombre = nombreUsado(d.nombre, d.segundoNombre)
  let letras = materno
    ? paterno[0] + vocalInterna(paterno) + materno[0] + nombre[0]
    // Sin apellido materno: dos letras del paterno y dos del nombre
    : paterno.slice(0, 2).padEnd(2, 'X') + nombre.slice(0, 2).padEnd(2, 'X')
  if (ALTISONANTES.has(letras.replace(/Ñ/g, 'X'))) letras = letras.slice(0, 3) + 'X'
  return letras + fechaCorta(d.fechaNacimiento)
}

/** Penúltimo de la CURP: número si nació antes del 2000 y letra desde el 2000; el último siempre es número. */
export function reglaFinalCurp(fin: string, fechaNacimiento: string): string | undefined {
  if (fin.length < 2) return `Faltan ${2 - fin.length} caracteres: los 2 últimos de su CURP.`
  const desde2000 = fechaNacimiento >= '2000-01-01'
  if (desde2000 ? !/^[A-Z]$/.test(fin[0]) : !/^\d$/.test(fin[0])) {
    return desde2000 ? 'Si nació desde el 2000, el penúltimo es una letra.' : 'Si nació antes del 2000, el penúltimo es un número.'
  }
  return /^\d$/.test(fin[1]) ? undefined : 'El último carácter de la CURP es un número.'
}

export function reglaHomoclave(homoclave: string): string | undefined {
  if (homoclave.length < 3) return `Faltan ${3 - homoclave.length} caracteres de la homoclave.`
  return /^[A-Z0-9]{3}$/.test(homoclave) ? undefined : 'La homoclave son 3 letras o números.'
}
