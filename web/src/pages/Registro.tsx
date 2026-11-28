import { useEffect, useMemo, useState } from 'react'
import type { ChangeEvent, ReactNode, SubmitEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError, mensajeDeError } from '../api/cliente'
import { auth, catalogos, clientes } from '../api/servicios'
import type { AltaCliente, CatalogosPersonales, Pais } from '../api/tipos'
import { Aviso, CampoContrasena, Pasos } from '../components/Comunes'
import { Icono } from '../components/Iconos'
import { PantallaAcceso } from '../components/PantallaAcceso'
import { ENTIDADES, curpBase, reglaFinalCurp, reglaHomoclave, rfcBase } from '../registro/claves'

const VACIO = {
  nombre: '', segundoNombre: '', apellidoPaterno: '', apellidoMaterno: '', fechaNacimiento: '',
  curp: '', rfc: '', curpFin: '', rfcHomoclave: '', curpManual: '', rfcManual: '', entidad: '', sexo: 'M', nacionalidad: 'Mexicana', nacionalidadOtra: '', estadoCivil: 'SOLTERO',
  correoElectronico: '', nombreUsuario: '', contrasena: '', confirmar: '',
  telefonoMovil: '', telefonoAlternativo: '', ocupacion: '', ocupacionOtra: '', empresa: '', rangoIngreso: '', ingresoMensual: '',
  calle: '', numeroExterior: '', numeroInterior: '', colonia: '', municipio: '', estado: '', codigoPostal: '',
  paisCodigo: 'MX', pais: 'México',
}
type Formulario = typeof VACIO
type Campo = keyof Formulario

/** Catálogos de respaldo por si la API de catálogos no responde. */
const PERSONALES_BASE: CatalogosPersonales = {
  sexos: [{ valor: 'M', texto: 'Masculino' }, { valor: 'F', texto: 'Femenino' }, { valor: 'O', texto: 'Otro' }],
  estadosCiviles: [
    { valor: 'SOLTERO', texto: 'Soltero(a)' }, { valor: 'CASADO', texto: 'Casado(a)' }, { valor: 'DIVORCIADO', texto: 'Divorciado(a)' },
    { valor: 'VIUDO', texto: 'Viudo(a)' }, { valor: 'UNION_LIBRE', texto: 'Unión libre' },
  ],
  nacionalidades: ['Mexicana', 'Otra'],
  ocupaciones: ['Empleado(a)', 'Estudiante', 'Comerciante', 'Otra'],
  rangosIngreso: [
    ...Array.from({ length: 10 }, (_, i) => ({
      valor: `${(i + 1) * 10000}.00`,
      texto: `$${(i === 0 ? 1 : i * 10000 + 1).toLocaleString('es-MX')} a $${((i + 1) * 10000).toLocaleString('es-MX')}`,
    })),
    { valor: '1000000.00', texto: 'Más de $100,000' },
  ],
}

/** Estructura de la CURP: 4 letras, fecha, sexo, entidad, 3 consonantes, homoclave y dígito. */
const CURP_FORMA = /^[A-Z][AEIOUX][A-Z]{2}\d{6}[HMX][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[0-9A-Z]\d$/
const ENTIDADES_CURP = new Set(['AS', 'BC', 'BS', 'CC', 'CL', 'CM', 'CS', 'CH', 'DF', 'DG', 'GT', 'GR', 'HG', 'JC', 'MC', 'MN',
  'MS', 'NT', 'NL', 'OC', 'PL', 'QT', 'QR', 'SP', 'SL', 'SR', 'TC', 'TS', 'TL', 'VZ', 'YN', 'ZS', 'NE'])

/** Misma regla que el backend: forma, mes 01-12, día 01-31 y entidad federativa válida. */
function curpValida(curp: string): boolean {
  if (!CURP_FORMA.test(curp)) return false
  const mes = Number(curp.slice(6, 8))
  const dia = Number(curp.slice(8, 10))
  return mes >= 1 && mes <= 12 && dia >= 1 && dia <= 31 && ENTIDADES_CURP.has(curp.slice(11, 13))
}
const RFC = /^[A-Z&Ñ]{3,4}\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])[A-Z0-9]{3}$/
const CORREO = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const CP_GENERAL = /^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$/
const REQUISITOS: { texto: string; cumple: (c: string) => boolean }[] = [
  { texto: 'De 12 a 100 caracteres', cumple: (c) => c.length >= 12 && c.length <= 100 },
  { texto: 'Una letra mayúscula', cumple: (c) => /\p{Lu}/u.test(c) },
  { texto: 'Una letra minúscula', cumple: (c) => /\p{Ll}/u.test(c) },
  { texto: 'Un número', cumple: (c) => /\d/.test(c) },
  { texto: 'Un carácter especial (@$!%*?&.#_-)', cumple: (c) => /[@$!%*?&.#_-]/.test(c) },
  { texto: 'Sin espacios', cumple: (c) => c.length > 0 && !/\s/.test(c) },
]

/** Fecha máxima de nacimiento: el cliente debe tener 18 años cumplidos. */
function fechaMaxima(): string {
  const hoy = new Date()
  hoy.setFullYear(hoy.getFullYear() - 18)
  return hoy.toISOString().slice(0, 10)
}

/** Nombre o apellido: solo letras del español (con acentos, Ü y Ñ) y espacios simples, entre un mínimo y un máximo. */
function reglaNombre(obligatorio: boolean, minimo = 2, maximo = 50) {
  return (v: string): string | undefined => {
    const t = v.trim()
    if (!t) return obligatorio ? 'Obligatorio.' : undefined
    if (!/^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]+$/.test(t)) return 'Solo letras y espacios, sin números ni símbolos.'
    if (/ {2}/.test(t)) return 'Sin espacios dobles.'
    if (t.length < minimo) return `Mínimo ${minimo} letras.`
    return t.length > maximo ? `Máximo ${maximo} letras.` : undefined
  }
}

function reglaObligatorio(minimo = 1) {
  return (v: string): string | undefined => {
    const t = v.trim()
    if (!t) return 'Obligatorio.'
    return t.length < minimo ? `Mínimo ${minimo} caracteres.` : undefined
  }
}

function reglaTelefono(obligatorio: boolean) {
  return (v: string): string | undefined => {
    if (!v) return obligatorio ? 'Obligatorio.' : undefined
    if (v.length < 10) return `Faltan ${10 - v.length} dígitos (son 10).`
    return /^0+$/.test(v) ? 'No puede ser solo ceros.' : undefined
  }
}

/** Reglas de cada campo (las mismas que valida la API). Se evalúan en cada tecla. */
const REGLAS: Partial<Record<Campo, (f: Formulario) => string | undefined>> = {
  nombre: (f) => reglaNombre(true)(f.nombre),
  segundoNombre: (f) => reglaNombre(false, 2, 200)(f.segundoNombre),
  apellidoPaterno: (f) => reglaNombre(true, 3, 62)(f.apellidoPaterno),
  // Obligatorio para nacionalidad mexicana; otras (p. ej. Estados Unidos) pueden no tener apellido materno
  apellidoMaterno: (f) => reglaNombre(f.nacionalidad === 'Mexicana', 3, 62)(f.apellidoMaterno),
  fechaNacimiento: (f) => {
    if (!f.fechaNacimiento) return 'Seleccione su fecha de nacimiento.'
    if (f.fechaNacimiento < '1900-01-01') return 'Fecha no válida.'
    return f.fechaNacimiento > fechaMaxima() ? 'Debe tener 18 años cumplidos.' : undefined
  },
  curp: (f) => {
    if (!f.curp) return 'Obligatoria.'
    if (f.curp.length < 18) return `Faltan ${18 - f.curp.length} caracteres (son 18).`
    return curpValida(f.curp) ? undefined : 'No cumple el formato oficial de la CURP.'
  },
  rfc: (f) => {
    if (!f.rfc) return 'Obligatorio.'
    if (f.rfc.length < 12) return `Faltan ${12 - f.rfc.length} caracteres (son 12 o 13).`
    return RFC.test(f.rfc) ? undefined : 'No cumple el formato oficial del RFC.'
  },
  nacionalidad: (f) => (f.nacionalidad ? undefined : 'Seleccione su nacionalidad.'),
  entidad: (f) => (f.entidad ? undefined : 'Seleccione su estado de nacimiento (para calcular la CURP).'),
  nacionalidadOtra: (f) => (f.nacionalidad === 'Otra' ? reglaNombre(true)(f.nacionalidadOtra) : undefined),
  correoElectronico: (f) => {
    const t = f.correoElectronico.trim()
    if (!t) return 'Obligatorio.'
    return CORREO.test(t) ? undefined : 'Escriba un correo válido, por ejemplo nombre@dominio.com.'
  },
  nombreUsuario: (f) => {
    const t = f.nombreUsuario.trim()
    if (!t) return 'Obligatorio.'
    if (!/^[a-zA-Z0-9._-]+$/.test(t)) return 'Solo letras, números, ".", "_" o "-".'
    return t.length < 4 ? `Mínimo 4 caracteres (lleva ${t.length}).` : undefined
  },
  contrasena: (f) => {
    const faltan = REQUISITOS.filter((r) => !r.cumple(f.contrasena)).map((r) => r.texto.toLowerCase())
    return faltan.length ? `Falta: ${faltan.join(', ')}.` : undefined
  },
  confirmar: (f) => {
    if (!f.confirmar) return 'Confirme su contraseña.'
    return f.confirmar === f.contrasena ? undefined : 'Las contraseñas no coinciden.'
  },
  telefonoMovil: (f) => reglaTelefono(true)(f.telefonoMovil),
  telefonoAlternativo: (f) => {
    const error = reglaTelefono(false)(f.telefonoAlternativo)
    if (error) return error
    return f.telefonoAlternativo && f.telefonoAlternativo === f.telefonoMovil ? 'Debe ser distinto del teléfono móvil.' : undefined
  },
  paisCodigo: (f) => (f.paisCodigo ? undefined : 'Seleccione su país.'),
  codigoPostal: (f) => {
    if (!f.codigoPostal) return 'Obligatorio.'
    if (f.paisCodigo === 'MX') {
      return /^\d{5}$/.test(f.codigoPostal) ? undefined : `En México son 5 dígitos (lleva ${f.codigoPostal.length}).`
    }
    return CP_GENERAL.test(f.codigoPostal) ? undefined : 'De 3 a 10 letras o números.'
  },
  estado: (f) => reglaObligatorio()(f.estado),
  municipio: (f) => reglaObligatorio()(f.municipio),
  colonia: (f) => reglaObligatorio()(f.colonia),
  calle: (f) => reglaObligatorio(3)(f.calle),
  numeroExterior: (f) => reglaObligatorio()(f.numeroExterior),
  ocupacion: (f) => (f.ocupacion ? undefined : 'Seleccione su ocupación.'),
  ocupacionOtra: (f) => (f.ocupacion === 'Otra' ? reglaObligatorio(2)(f.ocupacionOtra) : undefined),
  empresa: (f) => reglaObligatorio(2)(f.empresa),
  rangoIngreso: (f) => (f.rangoIngreso ? undefined : 'Seleccione el rango de lo que gana al mes.'),
  ingresoMensual: (f) => {
    if (!f.rangoIngreso) return undefined
    if (!f.ingresoMensual) return 'Escriba cuánto gana al mes.'
    if (!/^\d{1,10}(\.\d{1,2})?$/.test(f.ingresoMensual)) return 'Solo números, con máximo 2 decimales.'
    const { minimo, maximo } = limitesRango(f.rangoIngreso)
    const ingreso = Number(f.ingresoMensual)
    if (ingreso < minimo) return `Según el rango que eligió, no puede ser menos de ${pesos(minimo)}.`
    return ingreso > maximo ? `Según el rango que eligió, no puede ser más de ${pesos(maximo)}.` : undefined
  },
}

const TITULOS = ['Datos personales', 'Acceso y contacto', 'Domicilio', 'Información laboral']
const CAMPOS_PASO: Campo[][] = [
  ['nombre', 'segundoNombre', 'apellidoPaterno', 'apellidoMaterno', 'fechaNacimiento', 'entidad', 'curpFin', 'curp', 'rfcHomoclave', 'rfc',
    'nacionalidad', 'nacionalidadOtra'],
  ['correoElectronico', 'nombreUsuario', 'contrasena', 'confirmar', 'telefonoMovil', 'telefonoAlternativo'],
  ['paisCodigo', 'codigoPostal', 'estado', 'municipio', 'colonia', 'calle', 'numeroExterior'],
  ['ocupacion', 'ocupacionOtra', 'empresa', 'rangoIngreso', 'ingresoMensual'],
]

/** Color de la barra de fuerza según cuántos requisitos cumple la contraseña. */
function colorDeFuerza(cumplidos: number): string {
  if (cumplidos <= 2) return 'var(--error)'
  return cumplidos <= 4 ? 'var(--pendiente)' : 'var(--exito)'
}

const OTRO = '__otro__'

/** Límites del rango de ingreso (mismas reglas que la API): $1 en el primero y "Más de $100,000" sin tope. */
function limitesRango(tope: string): { minimo: number; maximo: number } {
  const t = Number(tope)
  if (t >= 1000000) return { minimo: 100001, maximo: Number.POSITIVE_INFINITY }
  return { minimo: t === 10000 ? 1 : t - 9999, maximo: t }
}

function pesos(valor: number): string {
  return valor.toLocaleString('es-MX', { style: 'currency', currency: 'MXN' })
}

function textoRango(tope: string): string {
  const { minimo, maximo } = limitesRango(tope)
  return Number.isFinite(maximo) ? `Entre ${pesos(minimo)} y ${pesos(maximo)}.` : `${pesos(minimo)} o más.`
}

/** Opciones de una lista; si el valor actual no viene en ella (p. ej. lo dio el código postal), se agrega. */
function opcionesCon(lista: string[], actual: string): { valor: string; texto: string }[] {
  const todas = actual && !lista.includes(actual) ? [actual, ...lista] : lista
  return todas.map((v) => ({ valor: v, texto: v }))
}

/** Compara nombres sin acentos ni mayúsculas (p. ej. "Ciudad de México" y "ciudad de mexico"). */
function normal(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim()
}

/** Registro de un cliente nuevo en 4 pasos. Al terminar se envía un código al correo para confirmarlo. */
export function Registro() {
  const navegar = useNavigate()
  const [f, setF] = useState<Formulario>(VACIO)
  const [paso, setPaso] = useState(0)
  const [tocados, setTocados] = useState<Set<Campo>>(new Set())
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const [personales, setPersonales] = useState<CatalogosPersonales>(PERSONALES_BASE)
  const [paises, setPaises] = useState<Pais[] | null>(null)
  const [estados, setEstados] = useState<string[]>([])
  const [ciudades, setCiudades] = useState<string[]>([])
  const [lugaresCp, setLugaresCp] = useState<string[]>([])
  const [avisoCp, setAvisoCp] = useState<{ tipo: 'info' | 'pendiente'; texto: string } | null>(null)
  const [disponibilidad, setDisponibilidad] = useState<Partial<Record<CampoUnico, EstadoDisponible>>>({})
  const [mensajesUnicos, setMensajesUnicos] = useState<Partial<Record<CampoUnico, string>>>({})
  /** Municipio que dio el código postal (catálogo SEPOMEX): estado y municipio se llenan solos. */
  const [municipioDelCp, setMunicipioDelCp] = useState<string | null>(null)
  const [cambiarUbicacion, setCambiarUbicacion] = useState(false)
  const [municipioOtro, setMunicipioOtro] = useState(false)
  const [coloniaOtra, setColoniaOtra] = useState(false)

  // CURP y RFC: la parte que se deduce de los datos se calcula sola; la persona completa el resto
  const datosClave = {
    nombre: f.nombre, segundoNombre: f.segundoNombre, apellidoPaterno: f.apellidoPaterno, apellidoMaterno: f.apellidoMaterno,
    fechaNacimiento: f.fechaNacimiento, sexo: f.sexo, entidad: f.entidad,
  }
  const curpPrefijo = curpBase(datosClave)
  const rfcPrefijo = rfcBase(datosClave)
  const curpFinal = f.curpManual ? f.curp : curpPrefijo ? curpPrefijo + f.curpFin : ''
  const rfcFinal = f.rfcManual ? f.rfc : rfcPrefijo ? rfcPrefijo + f.rfcHomoclave : ''

  // Catálogos al abrir la pantalla; si fallan, se usan los de respaldo y el país se escribe a mano
  useEffect(() => {
    catalogos.personales().then((r) => r.datos && setPersonales(r.datos)).catch(() => undefined)
    catalogos.paises().then((r) => setPaises(r.datos ?? null)).catch(() => setPaises(null))
  }, [])

  // Estados del país elegido
  useEffect(() => {
    setEstados([])
    if (!f.paisCodigo) return
    catalogos.estados(f.paisCodigo).then((r) => setEstados(r.datos ?? [])).catch(() => setEstados([]))
  }, [f.paisCodigo])

  // Ciudades o municipios del estado elegido (solo si el estado es uno del catálogo)
  const estadoDelCatalogo = estados.find((e) => normal(e) === normal(f.estado))
  useEffect(() => {
    setCiudades([])
    if (!estadoDelCatalogo) return
    catalogos.ciudades(f.paisCodigo, estadoDelCatalogo).then((r) => setCiudades(r.datos ?? [])).catch(() => setCiudades([]))
  }, [f.paisCodigo, estadoDelCatalogo])

  // Búsqueda del código postal: llena el estado y sugiere colonias (México) o ciudades (otros países)
  const cpCompleto = !REGLAS.codigoPostal!(f)
  useEffect(() => {
    setLugaresCp([])
    setAvisoCp(null)
    setMunicipioDelCp(null)
    setCambiarUbicacion(false)
    setColoniaOtra(false)
    if (!cpCompleto) return
    const t = setTimeout(() => {
      catalogos.codigoPostal(f.paisCodigo, f.codigoPostal)
        .then((r) => {
          const datos = r.datos
          if (!datos) return
          const lugares = datos.lugares
          setLugaresCp(lugares)
          const deMexico = f.paisCodigo === 'MX'
          setMunicipioDelCp(datos.municipio ?? null)
          setAvisoCp(deMexico && lugares.length > 1
            ? { tipo: 'info', texto: `Este código postal tiene ${lugares.length} colonias: elija la suya.` }
            : null)
          setF((a) => {
            const estado = datos.estado
              ? estados.find((e) => normal(e).includes(normal(datos.estado!)) || normal(datos.estado!).includes(normal(e))) ?? datos.estado
              : a.estado
            const unico = lugares.length === 1 ? lugares[0] : ''
            return {
              ...a,
              // El código postal manda: estado, municipio y colonia se reemplazan con los suyos
              estado,
              municipio: datos.municipio ?? (!deMexico && unico ? unico : a.municipio),
              colonia: deMexico ? unico : a.colonia,
            }
          })
        })
        .catch((err) => {
          const noEncontrado = err instanceof ApiError && err.status === 404
          setAvisoCp({ tipo: 'pendiente', texto: noEncontrado ? 'No encontramos ese código postal; escriba la dirección a mano.' : mensajeDeError(err) })
        })
    }, 400)
    return () => clearTimeout(t)
    // estados se usa solo para emparejar nombres; no debe volver a disparar la búsqueda
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [f.paisCodigo, f.codigoPostal, cpCompleto])

  const errores = useMemo(() => {
    const e: Partial<Record<Campo, string>> = {}
    for (const [c, regla] of Object.entries(REGLAS) as [Campo, (f: Formulario) => string | undefined][]) {
      const m = regla(f)
      if (m) e[c] = m
    }
    const faltanDatos = 'Primero llene nombre, apellidos, fecha de nacimiento, sexo y estado de nacimiento.'
    if (f.curpManual) {
      delete e.curpFin
    } else {
      delete e.curp
      const m = !curpPrefijo ? faltanDatos : reglaFinalCurp(f.curpFin, f.fechaNacimiento)
        ?? (curpValida(curpFinal) ? undefined : 'Con estos datos la CURP no es válida; revíselos o escríbala completa.')
      if (m) e.curpFin = m
    }
    if (f.rfcManual) {
      delete e.rfcHomoclave
    } else {
      delete e.rfc
      const m = !rfcPrefijo ? faltanDatos : reglaHomoclave(f.rfcHomoclave)
        ?? (RFC.test(rfcFinal) ? undefined : 'Con estos datos el RFC no es válido; revíselos o escríbalo completo.')
      if (m) e.rfcHomoclave = m
    }
    // Datos que ya usa otra cuenta
    // En CURP y RFC el mensaje va en el campo que se está usando: la parte final o la clave completa
    const campoDe: Record<CampoUnico, Campo> = {
      correo: 'correoElectronico',
      usuario: 'nombreUsuario',
      curp: f.curpManual ? 'curp' : 'curpFin',
      rfc: f.rfcManual ? 'rfc' : 'rfcHomoclave',
    }
    for (const unico of Object.keys(campoDe) as CampoUnico[]) {
      if (disponibilidad[unico] === 'ocupado') e[campoDe[unico]] = MENSAJE_OCUPADO[unico]
      if (disponibilidad[unico] === 'invalido') e[campoDe[unico]] = mensajesUnicos[unico]
    }
    return e
  }, [f, curpPrefijo, rfcPrefijo, curpFinal, rfcFinal, disponibilidad, mensajesUnicos])

  // Revisión en vivo (al dejar de escribir) de que correo, usuario, CURP y RFC no estén registrados
  const valoresUnicos: Record<CampoUnico, string | null> = {
    correo: !REGLAS.correoElectronico!(f) ? f.correoElectronico.trim().toLowerCase() : null,
    usuario: !REGLAS.nombreUsuario!(f) ? f.nombreUsuario.trim().toLowerCase() : null,
    curp: curpValida(curpFinal) ? curpFinal : null,
    rfc: RFC.test(rfcFinal) ? rfcFinal : null,
  }
  useRevision('correo', valoresUnicos.correo, setDisponibilidad, setMensajesUnicos)
  useRevision('usuario', valoresUnicos.usuario, setDisponibilidad, setMensajesUnicos)
  useRevision('curp', valoresUnicos.curp, setDisponibilidad, setMensajesUnicos)
  useRevision('rfc', valoresUnicos.rfc, setDisponibilidad, setMensajesUnicos)

  const visible = (c: Campo) => (tocados.has(c) ? errores[c] : undefined)
  const marcar = (...campos: Campo[]) => setTocados((t) => new Set([...t, ...campos]))

  function asignar(campo: Campo, valor: string) {
    setF((actual) => ({ ...actual, [campo]: valor }))
    marcar(campo)
  }

  const cambiar = (campo: Campo, transformar?: (v: string) => string) => (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    asignar(campo, transformar ? transformar(e.target.value) : e.target.value)
  const digitos = (max: number) => (v: string) => v.replace(/\D/g, '').slice(0, max)
  const mayusculas = (v: string) => v.toUpperCase().replace(/\s/g, '')

  function cambiarPais(e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) {
    const codigo = e.target.value
    const nombre = paises?.find((p) => p.codigo === codigo)?.nombre ?? ''
    setF((a) => ({ ...a, paisCodigo: codigo, pais: nombre, codigoPostal: '', estado: '', municipio: '', colonia: '' }))
    marcar('paisCodigo')
  }

  /** Disponibilidad que se muestra bajo un campo (correo, usuario, CURP o RFC). */
  const estadoUnico = (c: Campo): EstadoDisponible | undefined => {
    const unico = (Object.entries(CAMPOS_UNICOS) as [CampoUnico, Campo[]][]).find(([, campos]) => campos.includes(c))?.[0]
    return unico ? disponibilidad[unico] : undefined
  }

  function pasoValido(): boolean {
    if (CAMPOS_PASO[paso].some((c) => estadoUnico(c) === 'revisando')) {
      setError('Espere un momento: estamos revisando que sus datos no estén registrados.')
      return false
    }
    marcar(...CAMPOS_PASO[paso])
    return CAMPOS_PASO[paso].every((c) => !errores[c])
  }

  async function enviar(e: SubmitEvent<HTMLFormElement>) {
    e.preventDefault()
    setError(null)
    if (!pasoValido()) return
    if (paso < TITULOS.length - 1) {
      setPaso((p) => p + 1)
      return
    }
    setEnviando(true)
    const alta: AltaCliente = {
      nombre: f.nombre.trim(),
      segundoNombre: f.segundoNombre.trim() || undefined,
      apellidoPaterno: f.apellidoPaterno.trim(),
      apellidoMaterno: f.apellidoMaterno.trim() || undefined,
      fechaNacimiento: f.fechaNacimiento,
      curp: curpFinal,
      rfc: rfcFinal,
      sexo: f.sexo as AltaCliente['sexo'],
      nacionalidad: f.nacionalidad === 'Otra' ? f.nacionalidadOtra.trim() : f.nacionalidad,
      estadoCivil: f.estadoCivil as AltaCliente['estadoCivil'],
      correoElectronico: f.correoElectronico.trim(),
      nombreUsuario: f.nombreUsuario.trim(),
      contrasena: f.contrasena,
      telefonoMovil: f.telefonoMovil,
      telefonoAlternativo: f.telefonoAlternativo || undefined,
      ocupacion: f.ocupacion === 'Otra' ? f.ocupacionOtra.trim() : f.ocupacion,
      empresa: f.empresa.trim(),
      ingresoMensual: Number(f.ingresoMensual),
      rangoIngreso: Number(f.rangoIngreso),
      domicilio: {
        calle: f.calle.trim(),
        numeroExterior: f.numeroExterior.trim(),
        numeroInterior: f.numeroInterior.trim() || undefined,
        colonia: f.colonia.trim(),
        municipio: f.municipio.trim(),
        estado: f.estado.trim(),
        codigoPostal: f.codigoPostal.trim().toUpperCase(),
        pais: f.pais.trim() || 'México',
      },
    }
    try {
      const r = await auth.registrar(alta)
      void navegar('/login', {
        replace: true,
        state: { mensaje: r.mensaje, usuario: alta.nombreUsuario, verificar: r.datos?.tokenVerificacionCorreo },
      })
    } catch (err) {
      setError(mensajeDeError(err))
      // Si el dato duplicado es de un paso anterior, se regresa a ese paso
      if (err instanceof ApiError && err.status === 409) {
        if (/CURP|RFC/i.test(err.message)) setPaso(0)
        else if (/correo|usuario/i.test(err.message)) setPaso(1)
      }
    } finally {
      setEnviando(false)
    }
  }

  /** Campo de texto con su regla: en rojo desde la primera tecla hasta que se cumple, en verde al cumplirse. */
  const campo = (c: Campo, etiqueta: string, props: Record<string, unknown> = {}, ayuda?: ReactNode, transformar?: (v: string) => string) => (
    <label className="campo">
      <span>{etiqueta}</span>
      <input value={f[c]} onChange={cambiar(c, transformar)} aria-invalid={visible(c) ? true : undefined}
        className={tocados.has(c) && !errores[c] && f[c] ? 'valido' : undefined} {...props} />
      <MensajeCampo error={visible(c)} ok={tocados.has(c) && !errores[c] && !!f[c]} ayuda={ayuda} disponibilidad={estadoUnico(c)} />
    </label>
  )

  const seleccion = (c: Campo, etiqueta: string, opciones: { valor: string; texto: string }[], alCambiar = cambiar(c)) => (
    <label className="campo">
      <span>{etiqueta}</span>
      <select value={f[c]} onChange={alCambiar} aria-invalid={visible(c) ? true : undefined}>
        <option value="" disabled>Seleccione…</option>
        {opciones.map((o) => <option key={o.valor} value={o.valor}>{o.texto}</option>)}
      </select>
      <MensajeCampo error={visible(c)} />
    </label>
  )

  const comoOpciones = (lista: string[]) => lista.map((v) => ({ valor: v, texto: v }))
  const deMexico = f.paisCodigo === 'MX'
  const sugerenciasColonia = deMexico ? lugaresCp : []
  const sugerenciasMunicipio = deMexico ? ciudades : [...new Set([...lugaresCp, ...ciudades])]
  const cumplidos = REQUISITOS.filter((r) => r.cumple(f.contrasena)).length
  const colorFuerza = colorDeFuerza(cumplidos)
  let textoEnviar = enviando ? 'Creando cuenta…' : 'Crear cuenta'
  if (paso < TITULOS.length - 1) textoEnviar = 'Siguiente'

  return (
    <PantallaAcceso ancho>
      <div className="acceso-encabezado">
        <h1>Crear cuenta</h1>
        <p className="tenue">Paso {paso + 1} de {TITULOS.length}: {TITULOS[paso]}</p>
      </div>
      <Pasos pasos={TITULOS} actual={paso} />
      <form className="tarjeta formulario" onSubmit={enviar} noValidate>
        {paso === 0 && (
          <fieldset>
            <legend>Datos personales</legend>
            <div className="rejilla-campos">
              {campo('nombre', 'Nombre', { maxLength: 50, autoComplete: 'given-name' }, 'Solo letras, de 2 a 50.')}
              {campo('segundoNombre', 'Segundo nombre (opcional)', { maxLength: 200 }, 'Solo letras, de 2 a 200.')}
              {campo('apellidoPaterno', 'Apellido paterno', { maxLength: 62, autoComplete: 'family-name' }, 'Solo letras, de 3 a 62.')}
              {campo('apellidoMaterno', f.nacionalidad === 'Mexicana' ? 'Apellido materno' : 'Apellido materno (opcional)', { maxLength: 62 },
                f.nacionalidad === 'Mexicana' ? 'Solo letras, de 3 a 62.' : 'Opcional si no tiene: solo letras, de 3 a 62.')}
              {campo('fechaNacimiento', 'Fecha de nacimiento', { type: 'date', max: fechaMaxima(), min: '1900-01-01' }, 'Debe tener 18 años cumplidos.')}
              {seleccion('sexo', 'Sexo', personales.sexos)}
              {seleccion('entidad', 'Estado de nacimiento', ENTIDADES.map((e) => ({ valor: e.clave, texto: e.nombre })))}
              <ClaveAutomatica etiqueta="CURP" prefijo={curpPrefijo} largoPrefijo={16}
                manual={!!f.curpManual} valorManual={f.curp} fin={f.curpFin} largoFin={2}
                ayudaFin={f.fechaNacimiento >= '2000-01-01' ? 'Últimos 2: una letra y un número (vienen en su CURP).' : 'Últimos 2: dos números (vienen en su CURP).'}
                error={visible(f.curpManual ? 'curp' : 'curpFin')} disponibilidad={disponibilidad.curp}
                alCambiarFin={(v) => asignar('curpFin', mayusculas(v).replace(/[^A-Z0-9]/g, '').slice(0, 2))}
                alCambiarManual={(v) => asignar('curp', mayusculas(v).replace(/[^A-Z0-9]/g, '').slice(0, 18))}
                alAlternar={() => setF((a) => ({ ...a, curpManual: a.curpManual ? '' : '1', curp: a.curpManual ? a.curp : curpFinal }))} />
              <ClaveAutomatica etiqueta="RFC" prefijo={rfcPrefijo} largoPrefijo={10}
                manual={!!f.rfcManual} valorManual={f.rfc} fin={f.rfcHomoclave} largoFin={3}
                ayudaFin="Homoclave: 3 letras o números que le asignó el SAT (vienen en su constancia fiscal)."
                error={visible(f.rfcManual ? 'rfc' : 'rfcHomoclave')} disponibilidad={disponibilidad.rfc}
                alCambiarFin={(v) => asignar('rfcHomoclave', mayusculas(v).replace(/[^A-Z0-9]/g, '').slice(0, 3))}
                alCambiarManual={(v) => asignar('rfc', mayusculas(v).replace(/[^A-ZÑ&0-9]/g, '').slice(0, 13))}
                alAlternar={() => setF((a) => ({ ...a, rfcManual: a.rfcManual ? '' : '1', rfc: a.rfcManual ? a.rfc : rfcFinal }))} />
              {seleccion('nacionalidad', 'Nacionalidad', comoOpciones(personales.nacionalidades))}
              {f.nacionalidad === 'Otra' && campo('nacionalidadOtra', 'Escriba su nacionalidad', { maxLength: 50 })}
              {seleccion('estadoCivil', 'Estado civil', personales.estadosCiviles)}
            </div>
          </fieldset>
        )}

        {paso === 1 && (
          <fieldset>
            <legend>Acceso y contacto</legend>
            <div className="rejilla-campos">
              {campo('correoElectronico', 'Correo electrónico', { type: 'email', maxLength: 100, autoComplete: 'email' }, 'Le enviaremos un código para confirmarlo.')}
              {campo('nombreUsuario', 'Nombre de usuario', { maxLength: 50, autoComplete: 'username' }, 'De 4 a 50: letras, números, ".", "_" o "-".')}
              <CampoContrasena etiqueta="Contraseña" valor={f.contrasena} alCambiar={(v) => asignar('contrasena', v)}
                error={visible('contrasena')} maxLength={100} autoComplete="new-password" />
              <CampoContrasena etiqueta="Confirmar contraseña" valor={f.confirmar} alCambiar={(v) => asignar('confirmar', v)}
                error={visible('confirmar')} maxLength={100} autoComplete="new-password" />
            </div>
            {visible('confirmar') && <p className="error-campo chico" style={{ marginTop: '.4rem' }}>{visible('confirmar')}</p>}
            <div className="fuerza" aria-hidden="true" style={{ margin: '.9rem 0 .6rem' }}>
              <span style={{ width: `${(cumplidos / REQUISITOS.length) * 100}%`, background: colorFuerza }} />
            </div>
            <ul className="requisitos" aria-label="Requisitos de la contraseña">
              {REQUISITOS.map((r) => (
                <li key={r.texto} className={r.cumple(f.contrasena) ? 'cumple' : tocados.has('contrasena') ? 'falta' : ''}>
                  <Icono nombre={r.cumple(f.contrasena) ? 'check' : 'x'} tamanio={14} />
                  {r.texto}
                </li>
              ))}
            </ul>
            <div className="rejilla-campos" style={{ marginTop: '1rem' }}>
              {campo('telefonoMovil', 'Teléfono móvil', { inputMode: 'numeric', maxLength: 10, autoComplete: 'tel-national' }, '10 dígitos', digitos(10))}
              {campo('telefonoAlternativo', 'Teléfono alternativo (opcional)', { inputMode: 'numeric', maxLength: 10 }, undefined, digitos(10))}
            </div>
          </fieldset>
        )}

        {paso === 2 && (
          <fieldset>
            <legend>Domicilio</legend>
            <div className="rejilla-campos">
              {paises
                ? seleccion('paisCodigo', 'País', paises.map((p) => ({ valor: p.codigo, texto: p.nombre })), cambiarPais)
                : campo('pais', 'País', { maxLength: 50 })}
              {campo('codigoPostal', 'Código postal',
                { inputMode: deMexico ? 'numeric' : 'text', maxLength: deMexico ? 5 : 10, autoComplete: 'postal-code' },
                deMexico ? '5 dígitos: llenamos el estado y las colonias.' : 'Lo usamos para sugerir su ciudad.',
                deMexico ? digitos(5) : (v) => v.toUpperCase().replace(/[^A-Z0-9 -]/g, '').slice(0, 10))}
              {municipioDelCp && !cambiarUbicacion ? (
                <div className="ubicacion-cp">
                  <span className="ubicacion-icono" aria-hidden="true"><Icono nombre="check" tamanio={18} /></span>
                  <div>
                    <span className="tenue chico">Municipio y estado de su código postal</span>
                    <strong>{f.municipio}, {f.estado}</strong>
                  </div>
                  <button type="button" className="boton fantasma chico" onClick={() => setCambiarUbicacion(true)}>Cambiar</button>
                </div>
              ) : (
                <>
                  {estados.length
                    ? seleccion('estado', deMexico ? 'Estado' : 'Estado o provincia', opcionesCon(estados, f.estado))
                    : campo('estado', deMexico ? 'Estado' : 'Estado o provincia', { maxLength: 100, autoComplete: 'address-level1' })}
                  {sugerenciasMunicipio.length && !municipioOtro
                    ? seleccion('municipio', deMexico ? 'Municipio o alcaldía' : 'Ciudad',
                      [...opcionesCon(sugerenciasMunicipio, f.municipio), { valor: OTRO, texto: 'Otro (escribirlo)…' }],
                      (e) => (e.target.value === OTRO ? (setMunicipioOtro(true), asignar('municipio', '')) : asignar('municipio', e.target.value)))
                    : campo('municipio', deMexico ? 'Municipio o alcaldía' : 'Ciudad', { maxLength: 100, autoComplete: 'address-level2' })}
                </>
              )}
              {deMexico && sugerenciasColonia.length > 0 && !coloniaOtra
                ? seleccion('colonia', 'Colonia', [...opcionesCon(sugerenciasColonia, f.colonia), { valor: OTRO, texto: 'Mi colonia no aparece (escribirla)…' }],
                  (e) => (e.target.value === OTRO ? (setColoniaOtra(true), asignar('colonia', '')) : asignar('colonia', e.target.value)))
                : campo('colonia', deMexico ? 'Colonia' : 'Barrio o colonia', { maxLength: 100 })}
              {campo('calle', 'Calle', { maxLength: 100, autoComplete: 'address-line1' })}
              {campo('numeroExterior', 'Número exterior', { maxLength: 20 })}
              {campo('numeroInterior', 'Número interior (opcional)', { maxLength: 20 })}
            </div>
            {avisoCp && <div style={{ marginTop: '.9rem' }}><Aviso tipo={avisoCp.tipo}>{avisoCp.texto}</Aviso></div>}
          </fieldset>
        )}

        {paso === 3 && (
          <fieldset>
            <legend>Información laboral</legend>
            <div className="rejilla-campos">
              {seleccion('ocupacion', 'Ocupación', comoOpciones(personales.ocupaciones))}
              {f.ocupacion === 'Otra' && campo('ocupacionOtra', 'Escriba su ocupación', { maxLength: 100 })}
              {campo('empresa', 'Empresa', { maxLength: 100 })}
              {seleccion('rangoIngreso', 'Rango de ingreso mensual', personales.rangosIngreso ?? PERSONALES_BASE.rangosIngreso!,
                (e) => { asignar('rangoIngreso', e.target.value); setF((a) => ({ ...a, ingresoMensual: '' })) })}
              {f.rangoIngreso && campo('ingresoMensual', '¿Cuánto gana al mes? (MXN)', { inputMode: 'decimal', maxLength: 13 },
                textoRango(f.rangoIngreso), (v) => v.replace(/[^\d.]/g, ''))}
              <p className="tenue chico" style={{ gridColumn: '1 / -1', margin: 0 }}>
                En un mes no podrá depositar a su cuenta más de lo que gana.
              </p>
            </div>
          </fieldset>
        )}

        {error && <Aviso tipo="error">{error}</Aviso>}
        <div className="acciones fin">
          {paso > 0 && (
            <button type="button" className="boton secundario" onClick={() => setPaso((p) => p - 1)} disabled={enviando}>
              <Icono nombre="flechaIzq" tamanio={18} /> Anterior
            </button>
          )}
          <button type="submit" className="boton" disabled={enviando}>
            {textoEnviar}
            {paso < TITULOS.length - 1 && <Icono nombre="flechaDer" tamanio={18} />}
          </button>
        </div>
      </form>
      <p className="pie">¿Ya tiene cuenta? <Link to="/login">Inicie sesión</Link></p>
    </PantallaAcceso>
  )
}

/** Mensaje bajo el campo: la regla que falta (rojo), si ya está registrado, confirmación (verde) o la ayuda. */
function MensajeCampo({ error, ok = false, ayuda, disponibilidad }: Readonly<{
  error?: string; ok?: boolean; ayuda?: ReactNode; disponibilidad?: EstadoDisponible
}>) {
  if (error) return <span className="error-campo"><Icono nombre="x" tamanio={13} /> {error}</span>
  if (disponibilidad === 'revisando') return <span className="ayuda-campo">Revisando que no esté registrado…</span>
  if (ok || disponibilidad === 'libre') {
    return <span className="ok-campo"><Icono nombre="check" tamanio={13} /> {disponibilidad === 'libre' ? 'Disponible' : 'Correcto'}</span>
  }
  return ayuda ? <span className="ayuda-campo">{ayuda}</span> : null
}

type CampoUnico = 'correo' | 'usuario' | 'curp' | 'rfc'
type EstadoDisponible = 'revisando' | 'libre' | 'ocupado' | 'invalido'

/** Campos del formulario donde se muestra cada dato único (el primero es el de captura normal). */
const CAMPOS_UNICOS: Record<CampoUnico, Campo[]> = {
  correo: ['correoElectronico'],
  usuario: ['nombreUsuario'],
  curp: ['curpFin', 'curp'],
  rfc: ['rfcHomoclave', 'rfc'],
}

const MENSAJE_OCUPADO: Record<CampoUnico, string> = {
  correo: 'Este correo ya está registrado. Use otro o inicie sesión.',
  usuario: 'Este nombre de usuario ya está en uso. Elija otro.',
  curp: 'Ya existe una cuenta con esta CURP.',
  rfc: 'Ya existe una cuenta con este RFC.',
}

/** Pregunta a la API si el valor ya está registrado, 600 ms después de dejar de escribir. */
function useRevision(campo: CampoUnico, valor: string | null,
  guardar: (f: (a: Partial<Record<CampoUnico, EstadoDisponible>>) => Partial<Record<CampoUnico, EstadoDisponible>>) => void,
  guardarMensaje: (f: (a: Partial<Record<CampoUnico, string>>) => Partial<Record<CampoUnico, string>>) => void) {
  useEffect(() => {
    if (!valor) {
      guardar((a) => ({ ...a, [campo]: undefined }))
      return
    }
    guardar((a) => ({ ...a, [campo]: 'revisando' }))
    let vigente = true
    const t = setTimeout(() => {
      clientes.disponibilidad(campo, valor)
        .then((r) => vigente && guardar((a) => ({ ...a, [campo]: r.datos?.disponible ? 'libre' : 'ocupado' })))
        .catch((err) => {
          if (!vigente) return
          // 400: el dato no es válido (p. ej. el dominio del correo no existe)
          if (err instanceof ApiError && err.status === 400) {
            guardarMensaje((a) => ({ ...a, [campo]: err.message }))
            guardar((a) => ({ ...a, [campo]: 'invalido' }))
            return
          }
          // Si no se pudo revisar, se deja pasar: la API lo vuelve a validar al crear la cuenta
          guardar((a) => ({ ...a, [campo]: undefined }))
        })
    }, 600)
    return () => {
      vigente = false
      clearTimeout(t)
    }
  }, [campo, valor, guardar, guardarMensaje])
}

/** CURP o RFC: la parte calculada se muestra fija y la persona solo escribe lo que falta (o la clave completa). */
function ClaveAutomatica(props: Readonly<{
  etiqueta: string
  prefijo: string | null
  largoPrefijo: number
  manual: boolean
  valorManual: string
  fin: string
  largoFin: number
  ayudaFin: string
  error?: string
  disponibilidad?: EstadoDisponible
  alCambiarFin: (v: string) => void
  alCambiarManual: (v: string) => void
  alAlternar: () => void
}>) {
  const { etiqueta, prefijo, largoPrefijo, manual, valorManual, fin, largoFin, ayudaFin, error, disponibilidad } = props
  const completa = manual ? valorManual.length >= largoPrefijo + largoFin - (etiqueta === 'RFC' ? 1 : 0) : fin.length === largoFin
  return (
    <div className="campo clave-automatica">
      <span>{etiqueta}</span>
      {manual ? (
        <input value={valorManual} maxLength={largoPrefijo + largoFin} autoComplete="off" autoCapitalize="characters"
          aria-invalid={error ? true : undefined} onChange={(e) => props.alCambiarManual(e.target.value)} />
      ) : (
        <div className={`entrada-clave ${error ? 'con-error' : ''}`}>
          <span className="prefijo-clave" title="Se calcula con sus datos">{prefijo ?? '·'.repeat(largoPrefijo)}</span>
          <input value={fin} maxLength={largoFin} autoComplete="off" autoCapitalize="characters" disabled={!prefijo}
            aria-label={`Últimos ${largoFin} caracteres de su ${etiqueta}`} placeholder={'_'.repeat(largoFin)}
            aria-invalid={error ? true : undefined} onChange={(e) => props.alCambiarFin(e.target.value)} />
        </div>
      )}
      <MensajeCampo error={error} ok={!error && completa && !!prefijo} disponibilidad={disponibilidad}
        ayuda={manual ? `Escriba su ${etiqueta} completo.` : prefijo ? ayudaFin : `Se calcula al llenar sus datos.`} />
      <button type="button" className="enlace-boton" onClick={props.alAlternar}>
        {manual ? `Calcular mi ${etiqueta} automáticamente` : `Mi ${etiqueta} es diferente: escribirlo completo`}
      </button>
    </div>
  )
}
