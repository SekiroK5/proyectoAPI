import { useEffect, useState } from 'react'
import { ESCENAS } from './escenas'
import type { Escena } from './escenas'

const INTERVALO_MS = 5000

const sinMovimiento = () => typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

/**
 * Carrusel de ilustraciones que cambia solo cada 5 s. Se pausa al pasar el ratón o el foco, con el botón
 * de pausa, y no avanza si la persona pidió menos movimiento en su sistema.
 */
export function Carrusel({ escenas = ESCENAS }: Readonly<{ escenas?: Escena[] }>) {
  const [actual, setActual] = useState(0)
  const [pausado, setPausado] = useState(sinMovimiento)
  const [encima, setEncima] = useState(false)

  useEffect(() => {
    if (pausado || encima || escenas.length < 2) return
    const id = window.setInterval(() => setActual((i) => (i + 1) % escenas.length), INTERVALO_MS)
    return () => window.clearInterval(id)
  }, [pausado, encima, escenas.length])

  return (
    <section className="carrusel" aria-roledescription="carrusel" aria-label="Lo que puedes pagar"
      onMouseEnter={() => setEncima(true)} onMouseLeave={() => setEncima(false)}
      onFocus={() => setEncima(true)} onBlur={() => setEncima(false)}>
      <div className="carrusel-escena">
        {escenas.map((e, i) => (
          <div key={e.foto} className={`carrusel-diapositiva ${i === actual ? 'activa' : ''}`}
            aria-roledescription="diapositiva" aria-label={`${i + 1} de ${escenas.length}`} aria-hidden={i !== actual}>
            <div className="carrusel-texto">
              <span className="carrusel-etiqueta">{e.etiqueta}</span>
              <h2>{e.titulo}</h2>
              <p>{e.texto}</p>
            </div>
            <figure className="carrusel-foto">
              <img src={e.foto} alt={e.descripcion} width={900} height={600} loading={i === 0 ? 'eager' : 'lazy'}
                onError={(ev) => { if (!ev.currentTarget.src.endsWith('.svg')) ev.currentTarget.src = e.respaldo }} />
              <figcaption>
                Foto: <a href={e.enlaceAutor} target="_blank" rel="noreferrer noopener">{e.autor}</a> en Unsplash
              </figcaption>
            </figure>
          </div>
        ))}
      </div>
      <div className="carrusel-puntos">
        {escenas.map((e, i) => (
          <button key={e.foto} type="button" className={i === actual ? 'activo' : ''}
            aria-label={`Ver ${e.etiqueta}`} aria-current={i === actual} onClick={() => setActual(i)} />
        ))}
        <button type="button" className="enlace-boton carrusel-pausa"
          onClick={() => setPausado((p) => !p)}>
          {pausado ? 'Reanudar' : 'Pausar'}
        </button>
      </div>
    </section>
  )
}
