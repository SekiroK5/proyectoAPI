import type { ReactNode } from 'react'
import { Icono } from './Iconos'
import { Logotipo, NOMBRE_APP } from './Marca'

/** Estructura de login y registro: panel de marca a la izquierda y formulario a la derecha. */
export function PantallaAcceso({ children, ancho }: Readonly<{ children: ReactNode; ancho?: boolean }>) {
  return (
    <div className="pantalla-acceso">
      <aside className="panel-marca">
        <Logotipo tamanio={40} />
        <div>
          <span className="etiqueta-marca">Pagos sin filas</span>
          <h2>Tus servicios y recargas, <em>pagados al momento.</em></h2>
          <ul>
            <li><span><Icono nombre="rayo" /></span>Recargas y pagos al instante con folio</li>
            <li><span><Icono nombre="escudo" /></span>Doble verificación en cada pago</li>
            <li><span><Icono nombre="recibo" /></span>Historial de tus operaciones</li>
          </ul>
          <div className="tarjeta-muestra" aria-hidden="true">
            <div className="fila"><span>{NOMBRE_APP}</span><span className="chip-tarjeta" /></div>
            <div className="digitos">•••• •••• •••• 2048</div>
          </div>
        </div>
        <p className="lema chico">Tu misma cuenta funciona en la web y en la app móvil.</p>
      </aside>
      <main className="panel-formulario">
        <div className={ancho ? 'registro' : 'acceso'}>{children}</div>
      </main>
    </div>
  )
}
