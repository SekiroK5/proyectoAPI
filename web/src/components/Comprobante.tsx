import { useEffect, useRef, useState } from 'react'
import { pagos } from '../api/servicios'
import type { Comprobante as DatosComprobante, Transaccion } from '../api/tipos'
import { Cargando } from './Comunes'
import { DetalleTransaccion } from './DetalleTransaccion'
import { Icono } from './Iconos'

/**
 * Comprobante del pago tal cual el ticket que se manda por correo (mismo HTML: motivo, detalle, código de rechazo
 * y leyenda del producto), con botones para descargarlo o guardarlo como PDF. Si la API no responde, se muestra
 * el detalle de la transacción.
 */
export function Comprobante({ tx, leyenda }: Readonly<{ tx: Transaccion; leyenda?: string }>) {
  const [datos, setDatos] = useState<DatosComprobante | null>(null)
  const [fallo, setFallo] = useState(false)
  const [alto, setAlto] = useState(720)
  const marco = useRef<HTMLIFrameElement>(null)

  useEffect(() => {
    pagos.comprobante(tx.id)
      .then((r) => (r.datos ? setDatos(r.datos) : setFallo(true)))
      .catch(() => setFallo(true))
  }, [tx.id])

  if (fallo) return <DetalleTransaccion tx={tx} leyenda={leyenda} />
  if (!datos) return <Cargando texto="Generando comprobante…" />

  function ajustarAlto() {
    const documento = marco.current?.contentDocument
    if (documento) setAlto(documento.documentElement.scrollHeight + 4)
  }

  function descargar() {
    const url = URL.createObjectURL(new Blob([datos!.html], { type: 'text/html;charset=utf-8' }))
    const enlace = document.createElement('a')
    enlace.href = url
    enlace.download = datos!.nombreArchivo
    enlace.click()
    URL.revokeObjectURL(url)
  }

  return (
    <div className="comprobante">
      <iframe
        ref={marco}
        title={`Comprobante: ${datos.titulo}`}
        srcDoc={datos.html}
        sandbox="allow-same-origin allow-modals"
        onLoad={ajustarAlto}
        style={{ height: alto }}
      />
      <div className="acciones">
        <button type="button" className="boton secundario" onClick={descargar}>
          <Icono nombre="recibo" tamanio={18} /> Descargar comprobante
        </button>
        <button type="button" className="boton fantasma" onClick={() => marco.current?.contentWindow?.print()}>
          Guardar como PDF
        </button>
      </div>
    </div>
  )
}
