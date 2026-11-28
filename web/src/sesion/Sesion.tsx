import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { alPerderSesion, alRenovar, establecerToken, renovarSesion } from '../api/cliente'
import { auth } from '../api/servicios'
import type { TokenRespuesta } from '../api/tipos'

/**
 * Sesión del usuario. El token de acceso dura 5 minutos; 60 s antes de vencer se avisa al usuario para que
 * siga conectado (se renueva con el token de renovación, que rota en cada uso). Si no responde, la sesión se
 * cierra por inactividad. Los tokens viven en memoria y en sessionStorage (se borran al cerrar la pestaña).
 */
export interface DatosSesion {
  token: string
  tokenRenovacion: string | null
  nombreUsuario: string
  numeroCuenta: string
  expiraEn: number
  renovacionExpiraEn: number
}

interface ContextoSesion {
  sesion: DatosSesion | null
  iniciar: (token: TokenRespuesta) => void
  cerrar: () => Promise<void>
  /** Mensaje para la pantalla de login cuando la sesión se cerró sola. */
  aviso: string | null
}

const CLAVE = 'pagora.sesion'
const AVISO_ANTES_MS = 60_000
const Contexto = createContext<ContextoSesion | null>(null)

function leerGuardada(): DatosSesion | null {
  try {
    const texto = sessionStorage.getItem(CLAVE)
    if (!texto) return null
    const datos = JSON.parse(texto) as DatosSesion
    // Aunque el acceso haya vencido, si la renovación sigue vigente la sesión se recupera
    return datos.expiraEn > Date.now() || (datos.tokenRenovacion && datos.renovacionExpiraEn > Date.now()) ? datos : null
  } catch {
    return null
  }
}

function guardar(datos: DatosSesion) {
  try {
    sessionStorage.setItem(CLAVE, JSON.stringify(datos))
  } catch {
    /* sin sessionStorage la sesión dura mientras la página esté abierta */
  }
}

function desdeRespuesta(token: TokenRespuesta, anterior?: DatosSesion | null): DatosSesion {
  return {
    token: token.tokenAcceso,
    tokenRenovacion: token.tokenRenovacion ?? null,
    nombreUsuario: token.nombreUsuario ?? anterior?.nombreUsuario ?? '',
    numeroCuenta: token.numeroCuenta ?? anterior?.numeroCuenta ?? '',
    expiraEn: Date.now() + token.expiraEnSegundos * 1000,
    renovacionExpiraEn: Date.now() + (token.renovacionExpiraEnSegundos ?? 0) * 1000,
  }
}

export function ProveedorSesion({ children }: Readonly<{ children: ReactNode }>) {
  const [sesion, setSesion] = useState<DatosSesion | null>(() => {
    const guardada = leerGuardada()
    establecerToken(guardada?.token ?? null, guardada?.tokenRenovacion ?? null)
    return guardada
  })
  const [aviso, setAviso] = useState<string | null>(null)
  const [segundosRestantes, setSegundosRestantes] = useState<number | null>(null)

  const limpiar = useCallback((mensaje: string | null) => {
    establecerToken(null)
    try {
      sessionStorage.removeItem(CLAVE)
    } catch {
      /* almacenamiento no disponible: la sesión solo vivía en memoria */
    }
    setSegundosRestantes(null)
    setSesion(null)
    setAviso(mensaje)
  }, [])

  const iniciar = useCallback((token: TokenRespuesta) => {
    const datos = desdeRespuesta(token)
    establecerToken(datos.token, datos.tokenRenovacion)
    guardar(datos)
    setAviso(null)
    setSesion(datos)
  }, [])

  const cerrar = useCallback(async () => {
    try {
      // Revoca el token de acceso y la sesión de renovación en el servidor
      await auth.cerrarSesion()
    } catch {
      /* aunque el servidor no responda, la sesión local se cierra */
    }
    limpiar(null)
  }, [limpiar])

  // Cada renovación (por el aviso o por un 401) guarda los tokens nuevos
  useEffect(() => {
    alPerderSesion(() => limpiar('Su sesión terminó. Inicie sesión de nuevo.'))
    alRenovar((token) => {
      setSesion((anterior) => {
        const datos = desdeRespuesta(token, anterior)
        guardar(datos)
        return datos
      })
      setSegundosRestantes(null)
    })
  }, [limpiar])

  const seguirConectado = useCallback(async () => {
    if (!(await renovarSesion())) limpiar('Su sesión terminó. Inicie sesión de nuevo.')
  }, [limpiar])

  // Al recargar con el acceso vencido pero la renovación vigente, se renueva de inmediato
  useEffect(() => {
    if (sesion && sesion.expiraEn <= Date.now()) void seguirConectado()
    // Solo al montar
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // Aviso 60 s antes de vencer y cierre por inactividad si el usuario no responde
  useEffect(() => {
    if (!sesion) return
    const restante = sesion.expiraEn - Date.now()
    if (restante <= 0) return
    const avisar = window.setTimeout(() => setSegundosRestantes(Math.round(Math.min(restante, AVISO_ANTES_MS) / 1000)),
      Math.max(restante - AVISO_ANTES_MS, 0))
    const vencer = window.setTimeout(() => limpiar('Su sesión se cerró por inactividad. Inicie sesión de nuevo.'), restante)
    return () => {
      window.clearTimeout(avisar)
      window.clearTimeout(vencer)
    }
  }, [sesion, limpiar])

  // Cuenta regresiva del aviso
  useEffect(() => {
    if (segundosRestantes === null || segundosRestantes <= 0) return
    const t = window.setTimeout(() => setSegundosRestantes((s) => (s === null ? null : s - 1)), 1000)
    return () => window.clearTimeout(t)
  }, [segundosRestantes])

  const valor = useMemo(() => ({ sesion, iniciar, cerrar, aviso }), [sesion, iniciar, cerrar, aviso])
  return (
    <Contexto.Provider value={valor}>
      {children}
      {sesion && segundosRestantes !== null && (
        <div className="aviso-sesion" role="alertdialog" aria-labelledby="aviso-sesion-titulo" aria-describedby="aviso-sesion-texto">
          <strong id="aviso-sesion-titulo">Su sesión está por vencer</strong>
          <p id="aviso-sesion-texto">Por seguridad se cerrará en {Math.max(segundosRestantes, 0)} s si no hay actividad.</p>
          <div className="acciones">
            <button type="button" className="boton" onClick={() => void seguirConectado()}>Seguir conectado</button>
            <button type="button" className="boton secundario" onClick={() => void cerrar()}>Cerrar sesión</button>
          </div>
        </div>
      )}
    </Contexto.Provider>
  )
}

export function useSesion(): ContextoSesion {
  const contexto = useContext(Contexto)
  if (!contexto) {
    throw new Error('useSesion debe usarse dentro de ProveedorSesion')
  }
  return contexto
}
