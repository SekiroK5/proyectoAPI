import type { ReactNode } from 'react'
import { Carrusel } from './Carrusel'
import { Logotipo } from './Marca'

/** Estructura de login y registro: panel de marca con ilustraciones que rotan y el formulario a la derecha. */
export function PantallaAcceso({ children, ancho }: Readonly<{ children: ReactNode; ancho?: boolean }>) {
  return (
    <div className="pantalla-acceso">
      <aside className="panel-marca">
        <Logotipo tamanio={42} />
        <div>
          <span className="etiqueta-marca">Pagos en línea</span>
          <h2>Servicios y recargas, <em>seguros y al instante.</em></h2>
          <Carrusel />
        </div>
        <p className="lema chico">Tu misma cuenta funciona en la web y en la app móvil.</p>
      </aside>
      <main className="panel-formulario">
        <div className={ancho ? 'registro' : 'acceso'}>{children}</div>
      </main>
    </div>
  )
}
