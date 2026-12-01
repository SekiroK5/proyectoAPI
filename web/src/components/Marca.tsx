/** Nombre de la aplicación: se usa en encabezados, títulos y textos de marca. */
export const NOMBRE_APP = 'Cobalto'

/**
 * Isotipo de Cobalto: cuadrado redondeado azul cobalto con una "C" abierta y un punto celeste
 * que representa el pago completado.
 */
export function Isotipo({ tamanio = 36 }: Readonly<{ tamanio?: number }>) {
  return (
    <svg width={tamanio} height={tamanio} viewBox="0 0 40 40" aria-hidden="true" className="isotipo">
      <defs>
        <linearGradient id="isotipo-fondo" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#3466F6" />
          <stop offset="1" stopColor="#1A3FB8" />
        </linearGradient>
      </defs>
      <rect width="40" height="40" rx="11" fill="url(#isotipo-fondo)" />
      <path d="M26.6 13.4a9.3 9.3 0 1 0 0 13.2" fill="none" stroke="#FFFFFF" strokeWidth="4.4" strokeLinecap="round" />
      <circle cx="28.6" cy="20" r="2.7" fill="#7DD3FC" />
    </svg>
  )
}

/** Logotipo completo: isotipo más el nombre. */
export function Logotipo({ tamanio = 36 }: Readonly<{ tamanio?: number }>) {
  return (
    <span className="marca">
      <Isotipo tamanio={tamanio} />
      <span className="marca-nombre">{NOMBRE_APP}</span>
    </span>
  )
}
