/** Nombre de la aplicación: se usa en encabezados, títulos y textos de marca. */
export const NOMBRE_APP = 'Pagora'

/** Isotipo de Pagora: una "P" abierta con un punto que representa el pago completado. */
export function Isotipo({ tamanio = 36 }: Readonly<{ tamanio?: number }>) {
  return (
    <svg width={tamanio} height={tamanio} viewBox="0 0 40 40" aria-hidden="true" className="isotipo">
      <rect width="40" height="40" rx="12" fill="#C6F24E" />
      <path d="M13.5 30V10.5h8.5a7 7 0 0 1 0 14h-4.5" fill="none" stroke="#0C1D1B" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" />
      <circle cx="28.5" cy="29" r="2.7" fill="#0C1D1B" />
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
