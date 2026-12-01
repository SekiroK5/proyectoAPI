/**
 * Escena del carrusel: foto real de Unsplash (licencia libre, enlazada desde su servidor) con su texto y el
 * crédito del fotógrafo. Si la foto no carga se muestra la ilustración local de respaldo.
 */
export interface Escena {
  foto: string
  respaldo: string
  descripcion: string
  autor: string
  enlaceAutor: string
  etiqueta: string
  titulo: string
  texto: string
}

/** Foto de Unsplash recortada a 3:2 en el tamaño que se muestra. */
const unsplash = (id: string) => `https://images.unsplash.com/photo-${id}?w=900&h=600&fit=crop&auto=format&q=75`
/** Página de la foto, con los parámetros de referencia que pide la guía de Unsplash. */
const pagina = (id: string) => `https://unsplash.com/photos/${id}?utm_source=cobalto&utm_medium=referral`

/** Mismas escenas que la app móvil (mobile/lib/ui/carrusel.dart). */
export const ESCENAS: Escena[] = [
  {
    foto: unsplash('1512428559087-560fa5ceab42'), respaldo: '/ilustraciones/recargas.svg',
    descripcion: 'Persona usando su teléfono celular', autor: 'NordWood Themes', enlaceAutor: pagina('q8U1YgBaRQk'),
    etiqueta: 'Recargas', titulo: 'Tu saldo, al instante', texto: 'Telcel, AT&T, Movistar, Bait y más. Recarga en segundos y recibe tu folio.',
  },
  {
    foto: unsplash('1531776691428-a0096d20137c'), respaldo: '/ilustraciones/luz.svg',
    descripcion: 'Focos encendidos', autor: 'Federica Giusti', enlaceAutor: pagina('my6gx6s_Fr8'),
    etiqueta: 'Luz', titulo: 'Paga la luz sin filas', texto: 'Escribe tu número de servicio de CFE y listo: sin ventanillas ni horarios.',
  },
  {
    foto: unsplash('1521207418485-99c705420785'), respaldo: '/ilustraciones/agua.svg',
    descripcion: 'Llave de agua abierta', autor: 'Imani', enlaceAutor: pagina('vDQ-e3RtaoE'),
    etiqueta: 'Agua y gas', titulo: 'Servicios de casa', texto: 'Agua, gas y predial de tu municipio desde tu teléfono o tu compu.',
  },
  {
    foto: unsplash('1560169897-fc0cdbdfa4d5'), respaldo: '/ilustraciones/internet.svg',
    descripcion: 'Persona con el control remoto frente a la televisión', autor: 'Glenn Carstens-Peters', enlaceAutor: pagina('EOQhsfFBhRk'),
    etiqueta: 'Internet y TV', titulo: 'Siempre conectado', texto: 'Izzi, Totalplay, Megacable, Sky y plataformas de streaming.',
  },
  {
    foto: unsplash('1545785028-23ee5937cf69'), respaldo: '/ilustraciones/regalos.svg',
    descripcion: 'Mano sosteniendo una tarjeta de regalo', autor: 'Rob Laughter', enlaceAutor: pagina('Rv_UID0uyMM'),
    etiqueta: 'Tarjetas', titulo: 'Regala y juega', texto: 'Tarjetas de regalo y PINes de juegos con su código al momento.',
  },
]
