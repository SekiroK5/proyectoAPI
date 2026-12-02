import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { mensajeDeError } from '../api/cliente'
import { pagos } from '../api/servicios'
import type { EstatusTransaccion, Pagina, Transaccion } from '../api/tipos'
import { Aviso, Cargando, Estatus, Logo, Vacio, dinero, fecha } from '../components/Comunes'
import { Comprobante } from '../components/Comprobante'
import { Icono } from '../components/Iconos'

const TAMANIO = 10
const FILTROS: { valor: EstatusTransaccion | ''; texto: string }[] = [
  { valor: '', texto: 'Todos' },
  { valor: 'APLICADA', texto: 'Exitosos' },
  { valor: 'RECHAZADA', texto: 'Rechazados' },
  { valor: 'PENDIENTE_CONFIRMACION', texto: 'Pendientes' },
  { valor: 'REVISION_MANUAL', texto: 'En revisión' },
]

/** Referencia, teléfono o producto que identifica la operación en la lista. */
function detalleFila(tx: Transaccion): string | undefined {
  if (tx.referencia) return `Ref. ${tx.referencia}`
  if (tx.telefono && !tx.telefono.includes('1111111111')) return `Tel. ${tx.telefono}`
  return tx.producto
}

/** Historial de pagos del usuario de la sesión (la API solo devuelve sus operaciones). */
export function Historial() {
  const [pagina, setPagina] = useState(0)
  const [estatus, setEstatus] = useState<EstatusTransaccion | ''>('')
  const [desde, setDesde] = useState('')
  const [hasta, setHasta] = useState('')
  const rangoInvalido = !!desde && !!hasta && hasta < desde
  const [datos, setDatos] = useState<Pagina<Transaccion> | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let vigente = true
    setDatos(null)
    setError(null)
    if (rangoInvalido) return
    pagos
      .historial(pagina, TAMANIO, estatus || undefined, desde || undefined, hasta || undefined)
      .then((r) => vigente && setDatos(r.datos ?? null))
      .catch((err) => vigente && setError(mensajeDeError(err)))
    return () => { vigente = false }
  }, [pagina, estatus, desde, hasta, rangoInvalido])

  return (
    <section>
      <div className="titulo-seccion">
        <div>
          <h1>Historial de pagos</h1>
          <p className="tenue">{datos ? `${datos.totalElementos} operación(es)` : 'Sus recargas y pagos de servicios.'}</p>
        </div>
      </div>
      <fieldset className="chips" style={{ marginBottom: '1.25rem' }}>
        <legend className="oculto-visual">Filtrar por estatus</legend>
        {FILTROS.map((f) => (
          <button key={f.valor || 'todos'} type="button" className={`chip ${estatus === f.valor ? 'activo' : ''}`}
            aria-pressed={estatus === f.valor} onClick={() => { setPagina(0); setEstatus(f.valor) }}>
            {f.texto}
          </button>
        ))}
      </fieldset>
      <div className="filtro-fechas">
        <label className="campo">
          <span>Desde</span>
          <input type="date" value={desde} max={hasta || undefined} onChange={(e) => { setPagina(0); setDesde(e.target.value) }} />
        </label>
        <label className="campo">
          <span>Hasta</span>
          <input type="date" value={hasta} min={desde || undefined} aria-invalid={rangoInvalido || undefined}
            onChange={(e) => { setPagina(0); setHasta(e.target.value) }} />
          {rangoInvalido && <span className="error-campo">Debe ser igual o posterior a "Desde".</span>}
        </label>
        {(desde || hasta) && (
          <button type="button" className="boton fantasma chico" onClick={() => { setDesde(''); setHasta(''); setPagina(0) }}>
            Quitar fechas
          </button>
        )}
      </div>
      {error && <Aviso tipo="error">{error}</Aviso>}
      {!error && !datos && !rangoInvalido && <Cargando texto="Cargando historial…" />}
      {datos?.contenido.length === 0 && (
        <Vacio icono="recibo" ilustracion="/ilustraciones/recargas.svg" titulo={estatus ? 'Sin pagos con ese estatus' : 'Aún no tiene pagos'}
          accion={<Link className="boton" to="/catalogo">Ir al catálogo</Link>}>
          {estatus ? 'Pruebe con otro filtro.' : 'Cuando haga una recarga o pague un servicio aparecerá aquí.'}
        </Vacio>
      )}
      {!!datos?.contenido.length && (
        <>
          <ul className="lista-historial">
            {datos.contenido.map((tx) => (
              <li key={tx.id}>
                <Link to={`/historial/${tx.id}`} className="tarjeta fila-historial">
                  <Logo url={tx.logoUrl} nombre={tx.servicio} tamanio={44} />
                  <div className="fila-principal">
                    <strong>{tx.servicio ?? `Servicio ${tx.idServicio}`}</strong>
                    <span className="tenue chico">{fecha(tx.fecha)}</span>
                    <span className="tenue chico">
                      {detalleFila(tx)}
                    </span>
                  </div>
                  <div className="fila-lateral">
                    <strong>{dinero(tx.monto)}</strong>
                    <Estatus estatus={tx.estatus} />
                  </div>
                </Link>
              </li>
            ))}
          </ul>
          {datos.totalPaginas > 1 && (
            <div className="paginacion">
              <button type="button" className="boton secundario chico" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>
                <Icono nombre="flechaIzq" tamanio={16} /> Anterior
              </button>
              <span className="tenue chico">Página {datos.pagina + 1} de {datos.totalPaginas}</span>
              <button type="button" className="boton secundario chico" disabled={pagina + 1 >= datos.totalPaginas} onClick={() => setPagina(pagina + 1)}>
                Siguiente <Icono nombre="flechaDer" tamanio={16} />
              </button>
            </div>
          )}
        </>
      )}
    </section>
  )
}

/** Detalle de una transacción propia. */
export function DetalleHistorial() {
  const { id } = useParams()
  const [tx, setTx] = useState<Transaccion | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const numero = Number(id)
    if (!Number.isInteger(numero) || numero <= 0) {
      setError('Transacción no válida.')
      return
    }
    pagos.detalle(numero).then((r) => setTx(r.datos ?? null)).catch((err) => setError(mensajeDeError(err)))
  }, [id])

  return (
    <section style={{ maxWidth: 680, margin: '0 auto' }}>
      <Link to="/historial" className="volver"><Icono nombre="flechaIzq" tamanio={18} /> Historial</Link>
      {error && <Aviso tipo="error">{error}</Aviso>}
      {!error && !tx && <Cargando />}
      {tx && (
        // El comprobante completo, igual al ticket del correo y descargable
        <div className="tarjeta">
          <Comprobante tx={tx} />
        </div>
      )}
    </section>
  )
}
