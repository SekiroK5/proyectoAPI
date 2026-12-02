import type { ApiRespuesta, TokenRespuesta } from './tipos'

/** URL de la API Spring. En desarrollo apunta a la API local; se cambia con VITE_API_URL. */
export const API_URL: string = import.meta.env.VITE_API_URL ?? 'http://localhost:8081'

/** Mensaje con el que la API responde 401 cuando falta el token o ya no es válido. */
const SESION_REQUERIDA = 'Se requiere iniciar sesión'

/** Error de la API con su código HTTP y el mensaje (ya pensado para el usuario) que manda el servidor. */
export class ApiError extends Error {
  readonly status: number
  /** true si la sesión ya no es válida (token vencido, revocado o ausente). */
  readonly sesionVencida: boolean
  /** Datos que la API manda junto con el error (p. ej. el ticket de un pago rechazado). */
  readonly datos?: unknown

  constructor(status: number, mensaje: string, datos?: unknown) {
    super(mensaje)
    this.status = status
    this.datos = datos
    this.sesionVencida = status === 401 && mensaje.startsWith(SESION_REQUERIDA)
  }
}

let tokenActual: string | null = null
let tokenRenovacion: string | null = null
let alVencerSesion: (() => void) | null = null
let alRenovarSesion: ((datos: TokenRespuesta) => void) | null = null
/** Renovación en curso: si varias peticiones reciben 401 a la vez, todas esperan la misma (single-flight). */
let renovacionEnCurso: Promise<boolean> | null = null

export function establecerToken(token: string | null, renovacion: string | null = null): void {
  tokenActual = token
  tokenRenovacion = renovacion
}

/** La capa de sesión se registra aquí para cerrar sesión cuando la API indica que el token ya no sirve. */
export function alPerderSesion(callback: () => void): void {
  alVencerSesion = callback
}

/** La capa de sesión se registra aquí para guardar los tokens nuevos de cada renovación. */
export function alRenovar(callback: (datos: TokenRespuesta) => void): void {
  alRenovarSesion = callback
}

/**
 * Renueva la sesión con el token de renovación (un solo uso: la API entrega otro). Una sola llamada a la vez.
 * @returns true si se renovó; false si ya no hay sesión que renovar.
 */
export function renovarSesion(): Promise<boolean> {
  if (!tokenRenovacion) return Promise.resolve(false)
  renovacionEnCurso ??= (async () => {
    try {
      const r = await fetch(`${API_URL}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ tokenRenovacion }),
      })
      if (!r.ok) return false
      const json = (await r.json()) as ApiRespuesta<TokenRespuesta>
      if (!json.datos) return false
      establecerToken(json.datos.tokenAcceso, json.datos.tokenRenovacion ?? null)
      alRenovarSesion?.(json.datos)
      return true
    } catch {
      return false
    } finally {
      renovacionEnCurso = null
    }
  })()
  return renovacionEnCurso
}

/**
 * Llama a la API y devuelve la respuesta {codigo, mensaje, datos}. Lanza ApiError si el HTTP no es 2xx,
 * con el mensaje del servidor; si no hay conexión, con un mensaje genérico. Si el token de acceso venció,
 * renueva la sesión una vez y repite la petición.
 */
export async function llamar<T>(metodo: 'GET' | 'POST' | 'PATCH' | 'DELETE', ruta: string, cuerpo?: unknown, reintento = false): Promise<ApiRespuesta<T>> {
  const encabezados: Record<string, string> = {}
  if (cuerpo !== undefined) {
    encabezados['Content-Type'] = 'application/json'
  }
  if (tokenActual) {
    encabezados['Authorization'] = `Bearer ${tokenActual}`
  }

  let respuesta: Response
  try {
    respuesta = await fetch(`${API_URL}${ruta}`, {
      method: metodo,
      headers: encabezados,
      body: cuerpo !== undefined ? JSON.stringify(cuerpo) : undefined,
    })
  } catch {
    throw new ApiError(0, 'No hay conexión con el servidor. Verifique su red e intente de nuevo.')
  }

  let json: ApiRespuesta<T> | null = null
  try {
    json = (await respuesta.json()) as ApiRespuesta<T>
  } catch {
    json = null
  }

  if (!respuesta.ok) {
    const error = new ApiError(respuesta.status, json?.mensaje ?? `Error ${respuesta.status} del servidor.`, json?.datos ?? undefined)
    if (error.sesionVencida) {
      // Token de acceso vencido: se renueva una vez y se repite la petición
      if (!reintento && (await renovarSesion())) {
        return llamar<T>(metodo, ruta, cuerpo, true)
      }
      alVencerSesion?.()
    }
    throw error
  }
  return json ?? { codigo: 0, mensaje: '' }
}

/** Mensaje legible de cualquier error capturado. */
export function mensajeDeError(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message
  }
  return 'Ocurrió un error inesperado.'
}
