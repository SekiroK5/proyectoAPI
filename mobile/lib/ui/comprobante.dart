import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:share_plus/share_plus.dart';

import '../api/modelos.dart';
import 'comunes.dart';
import 'dependencias.dart';

/// Comprobante del pago tal cual el ticket que se manda por correo: mismo encabezado, monto con su estatus,
/// motivo, detalle (con el codigo de rechazo) e informacion del producto. Se puede descargar o compartir como
/// el mismo HTML del correo. Si la API no responde, se muestra el detalle de la transaccion.
class ComprobantePago extends StatefulWidget {
  const ComprobantePago({super.key, required this.tx});

  final Transaccion tx;

  @override
  State<ComprobantePago> createState() => _ComprobantePagoState();
}

class _ComprobantePagoState extends State<ComprobantePago> {
  Comprobante? _datos;
  bool _fallo = false;
  bool _compartiendo = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_datos == null && !_fallo) _cargar();
  }

  Future<void> _cargar() async {
    try {
      final r = await Dependencias.of(context).servicios.comprobante(widget.tx.id);
      if (mounted) setState(() => _datos = r.datos);
    } catch (_) {
      if (mounted) setState(() => _fallo = true);
    }
  }

  Future<void> _descargar() async {
    final c = _datos!;
    setState(() => _compartiendo = true);
    try {
      final archivo = XFile.fromData(utf8.encode(c.html), mimeType: 'text/html', name: c.nombreArchivo);
      await SharePlus.instance.share(ShareParams(
        files: [archivo],
        fileNameOverrides: [c.nombreArchivo],
        subject: '$nombreApp · ${c.titulo}',
      ));
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('No se pudo descargar el comprobante.')));
      }
    } finally {
      if (mounted) setState(() => _compartiendo = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_fallo) return DetalleTransaccion(tx: widget.tx);
    final c = _datos;
    if (c == null) return const Padding(padding: EdgeInsets.all(24), child: Center(child: CircularProgressIndicator()));
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _Ticket(c: c),
        const SizedBox(height: 12),
        OutlinedButton.icon(
          key: const Key('descargar-comprobante'),
          onPressed: _compartiendo ? null : _descargar,
          icon: const Icon(Icons.download_rounded),
          label: Text(_compartiendo ? 'Preparando…' : 'Descargar comprobante'),
        ),
      ],
    );
  }
}

/// Dibujo del ticket con la misma estructura y colores que el correo.
class _Ticket extends StatelessWidget {
  const _Ticket({required this.c});

  final Comprobante c;

  static const _tinta = Color(0xFF0B1B33);
  static const _tenue = Color(0xFF6B7891);
  static const _texto = Color(0xFF46546B);
  static const _borde = Color(0xFFE3E8F1);
  static const _codigos = {
    'Referencia', 'Folio de autorización', 'Id de transacción', 'PIN / folio de canje', 'Identificador (UPC)',
    'Cuenta de cargo', 'Código de rechazo',
  };

  (Color, Color, String) get _estatus => switch (c.estatus) {
        'APLICADA' => (const Color(0xFF0F7A55), const Color(0xFFE3F5EE), '✓'),
        'RECHAZADA' => (const Color(0xFFC0261B), const Color(0xFFFDECEA), '✕'),
        _ => (const Color(0xFF8A5300), const Color(0xFFFFF3D9), '⏳'),
      };

  Widget _etiqueta(String texto) => Padding(
        padding: const EdgeInsets.only(top: 22, bottom: 6),
        child: Text(texto.toUpperCase(),
            style: const TextStyle(fontSize: 11, letterSpacing: 1.2, fontWeight: FontWeight.w600, color: _tenue)),
      );

  @override
  Widget build(BuildContext context) {
    final (color, fondo, icono) = _estatus;
    return Container(
      key: const Key('comprobante'),
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: const Color(0xFFDFE4EE)),
      ),
      child: DefaultTextStyle(
        style: const TextStyle(color: _tinta, fontSize: 14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Franja azul superior (igual que el correo)
            const SizedBox(height: 4, child: ColoredBox(color: colorPrimario)),
            // Encabezado: marca a la izquierda, tipo de documento y fecha a la derecha
            Padding(
              padding: const EdgeInsets.fromLTRB(18, 16, 18, 14),
              child: Row(
                children: [
                  const Isotipo(tamanio: 30),
                  const SizedBox(width: 8),
                  const Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(nombreApp, style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15)),
                        Text('Pagos de servicios y recargas', style: TextStyle(fontSize: 10, color: _tenue)),
                      ],
                    ),
                  ),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      const Text('COMPROBANTE DE PAGO',
                          style: TextStyle(fontSize: 10, letterSpacing: 1, fontWeight: FontWeight.w700, color: colorPrimario)),
                      Text(c.fecha, style: const TextStyle(fontSize: 11, color: _tenue)),
                    ],
                  ),
                ],
              ),
            ),
            const Divider(height: 1, color: Color(0xFFE9EDF4)),
            Padding(
              padding: const EdgeInsets.fromLTRB(18, 20, 18, 20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(c.titulo, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w700)),
                  const SizedBox(height: 14),
                  // Monto con su estatus
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(border: Border.all(color: _borde), borderRadius: BorderRadius.circular(6)),
                    child: Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              const Text('MONTO',
                                  style: TextStyle(fontSize: 11, letterSpacing: 1.2, fontWeight: FontWeight.w600, color: _tenue)),
                              Text(c.importe, style: const TextStyle(fontSize: 26, fontWeight: FontWeight.w700)),
                              Text('${c.servicio} · ${c.producto}', style: const TextStyle(fontSize: 12, color: _tenue)),
                            ],
                          ),
                        ),
                        Container(
                          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                          decoration: BoxDecoration(color: fondo, borderRadius: BorderRadius.circular(999)),
                          child: Text('$icono ${c.titulo}',
                              style: TextStyle(color: color, fontSize: 11, fontWeight: FontWeight.w700)),
                        ),
                      ],
                    ),
                  ),
                  // Motivo (rechazo o en proceso)
                  if (c.motivo != null) ...[
                    const SizedBox(height: 14),
                    Container(
                      key: const Key('comprobante-motivo'),
                      padding: const EdgeInsets.fromLTRB(14, 11, 14, 11),
                      decoration: BoxDecoration(color: fondo, border: Border(left: BorderSide(color: color, width: 3))),
                      child: Text(
                        '${c.motivo}${c.importeDevuelto ? ' El importe se devolvió a tu cuenta.' : ''}',
                        style: const TextStyle(fontSize: 13, height: 1.5, color: Color(0xFF33405A)),
                      ),
                    ),
                  ],
                  _etiqueta('Detalle de la operación'),
                  for (var i = 0; i < c.filas.length; i++)
                    Container(
                      padding: const EdgeInsets.symmetric(vertical: 9),
                      decoration: BoxDecoration(
                        border: i < c.filas.length - 1 ? const Border(bottom: BorderSide(color: Color(0xFFEEF1F6))) : null,
                      ),
                      child: Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(flex: 4, child: Text(c.filas[i].$1, style: const TextStyle(fontSize: 13, color: _tenue))),
                          Expanded(
                            flex: 5,
                            child: SelectableText(
                              c.filas[i].$2,
                              textAlign: TextAlign.right,
                              style: TextStyle(
                                fontSize: 13,
                                fontWeight: FontWeight.w600,
                                fontFamily: _codigos.contains(c.filas[i].$1) ? 'monospace' : null,
                                color: c.filas[i].$1 == 'Código de rechazo' ? color : _tinta,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  // Leyenda del producto: por que pudo fallar y como tratarlo
                  if (c.leyenda != null) ...[
                    _etiqueta('Información del producto'),
                    Container(
                      key: const Key('comprobante-leyenda'),
                      padding: const EdgeInsets.all(12),
                      decoration: BoxDecoration(border: Border.all(color: _borde), borderRadius: BorderRadius.circular(6)),
                      child: Text(c.leyenda!, style: const TextStyle(fontSize: 13, height: 1.5, color: _texto)),
                    ),
                  ],
                  const SizedBox(height: 18),
                  const Text('¿No reconoces esta operación? Cambia tu contraseña de inmediato y contáctanos.',
                      style: TextStyle(fontSize: 12, color: _texto)),
                ],
              ),
            ),
            Container(
              padding: const EdgeInsets.fromLTRB(18, 12, 18, 14),
              decoration: const BoxDecoration(
                color: Color(0xFFF7F9FC),
                border: Border(top: BorderSide(color: Color(0xFFE9EDF4))),
              ),
              child: Text(
                'Conserva este comprobante para cualquier aclaración. Identificador de la operación: ${c.upc}.\n'
                '© $nombreApp · Pagos de servicios y recargas',
                style: const TextStyle(fontSize: 10, height: 1.5, color: Color(0xFF7A869C)),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
