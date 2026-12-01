import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_svg/flutter_svg.dart';

/// Escena del carrusel: foto real de Unsplash (licencia libre, enlazada desde su servidor) con su texto y el
/// credito del fotografo. Si la foto no carga se muestra la ilustracion local de respaldo. Son las mismas de la web.
class Escena {
  const Escena(this.idFoto, this.respaldo, this.autor, this.etiqueta, this.titulo, this.texto);

  final String idFoto;
  final String respaldo;
  final String autor;
  final String etiqueta;
  final String titulo;
  final String texto;

  /// Foto recortada a 3:2 en el tamano que se muestra.
  String get foto => 'https://images.unsplash.com/photo-$idFoto?w=900&h=600&fit=crop&auto=format&q=75';
}

const escenas = [
  Escena('1512428559087-560fa5ceab42', 'assets/ilustraciones/recargas.svg', 'NordWood Themes', 'Recargas',
      'Tu saldo, al instante', 'Telcel, AT&T, Movistar, Bait y más. Recarga en segundos y recibe tu folio.'),
  Escena('1531776691428-a0096d20137c', 'assets/ilustraciones/luz.svg', 'Federica Giusti', 'Luz', 'Paga la luz sin filas',
      'Escribe tu número de servicio de CFE y listo: sin ventanillas ni horarios.'),
  Escena('1521207418485-99c705420785', 'assets/ilustraciones/agua.svg', 'Imani', 'Agua y gas', 'Servicios de casa',
      'Agua, gas y predial de tu municipio desde tu teléfono o tu compu.'),
  Escena('1560169897-fc0cdbdfa4d5', 'assets/ilustraciones/internet.svg', 'Glenn Carstens-Peters', 'Internet y TV',
      'Siempre conectado', 'Izzi, Totalplay, Megacable, Sky y plataformas de streaming.'),
  Escena('1545785028-23ee5937cf69', 'assets/ilustraciones/regalos.svg', 'Rob Laughter', 'Tarjetas', 'Regala y juega',
      'Tarjetas de regalo y PINes de juegos con su código al momento.'),
];

/// Carrusel de fotos que cambia solo cada 5 s (igual que en la web). Se puede deslizar, tocar los
/// puntos o pausarlo, y no avanza si el sistema pide reducir animaciones.
class CarruselIlustraciones extends StatefulWidget {
  const CarruselIlustraciones({super.key, this.oscuro = false, this.altoImagen = 150});

  /// Colores para fondo azul marino (pantalla de acceso).
  final bool oscuro;
  final double altoImagen;

  @override
  State<CarruselIlustraciones> createState() => _CarruselIlustracionesState();
}

class _CarruselIlustracionesState extends State<CarruselIlustraciones> {
  final _paginas = PageController();
  Timer? _temporizador;
  int _actual = 0;
  bool _pausado = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _programar();
  }

  void _programar() {
    _temporizador?.cancel();
    final sinMovimiento = MediaQuery.maybeDisableAnimationsOf(context) ?? false;
    if (_pausado || sinMovimiento) return;
    _temporizador = Timer.periodic(const Duration(seconds: 5), (_) {
      if (!mounted || !_paginas.hasClients) return;
      _paginas.animateToPage((_actual + 1) % escenas.length,
          duration: const Duration(milliseconds: 500), curve: Curves.easeInOut);
    });
  }

  @override
  void dispose() {
    _temporizador?.cancel();
    _paginas.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colores = Theme.of(context).colorScheme;
    final titulo = widget.oscuro ? Colors.white : colores.onSurface;
    final texto = widget.oscuro ? const Color(0xFF9FB0CC) : colores.onSurfaceVariant;
    final etiqueta = widget.oscuro ? const Color(0xFF7DD3FC) : colores.primary;
    final punto = widget.oscuro ? Colors.white24 : colores.outlineVariant;
    return Semantics(
      label: 'Lo que puedes pagar',
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          SizedBox(
            height: widget.altoImagen + 92,
            child: PageView.builder(
              controller: _paginas,
              itemCount: escenas.length,
              onPageChanged: (i) => setState(() => _actual = i),
              itemBuilder: (context, i) {
                final e = escenas[i];
                return Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    ClipRRect(
                      borderRadius: BorderRadius.circular(14),
                      child: SizedBox(
                        height: widget.altoImagen,
                        width: double.infinity,
                        child: Stack(
                          fit: StackFit.expand,
                          children: [
                            Image.network(
                              e.foto,
                              fit: BoxFit.cover,
                              excludeFromSemantics: true,
                              webHtmlElementStrategy: WebHtmlElementStrategy.fallback,
                              loadingBuilder: (_, hijo, progreso) =>
                                  progreso == null ? hijo : ColoredBox(color: Theme.of(context).colorScheme.outlineVariant),
                              // Sin internet o si Unsplash no responde: ilustracion local
                              errorBuilder: (_, _, _) => SvgPicture.asset(e.respaldo, fit: BoxFit.cover, excludeFromSemantics: true),
                            ),
                            Positioned(
                              right: 6,
                              bottom: 6,
                              child: Container(
                                padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                                decoration: BoxDecoration(color: const Color(0x9E0B1B33), borderRadius: BorderRadius.circular(5)),
                                child: Text('Foto: ${e.autor} en Unsplash',
                                    style: const TextStyle(color: Colors.white, fontSize: 10)),
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 10),
                    Text(e.etiqueta.toUpperCase(),
                        style: TextStyle(fontSize: 11, letterSpacing: 1, fontWeight: FontWeight.w700, color: etiqueta)),
                    Text(e.titulo, style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700, color: titulo)),
                    Text(e.texto, maxLines: 2, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 13, color: texto)),
                  ],
                );
              },
            ),
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              for (var i = 0; i < escenas.length; i++)
                GestureDetector(
                  onTap: () => _paginas.animateToPage(i, duration: const Duration(milliseconds: 400), curve: Curves.easeInOut),
                  child: AnimatedContainer(
                    duration: const Duration(milliseconds: 300),
                    margin: const EdgeInsets.only(right: 6),
                    width: i == _actual ? 22 : 8,
                    height: 8,
                    decoration: BoxDecoration(
                      color: i == _actual ? etiqueta : punto,
                      borderRadius: BorderRadius.circular(8),
                    ),
                  ),
                ),
              const SizedBox(width: 4),
              TextButton(
                style: TextButton.styleFrom(
                    foregroundColor: texto, visualDensity: VisualDensity.compact, padding: const EdgeInsets.symmetric(horizontal: 6)),
                onPressed: () {
                  setState(() => _pausado = !_pausado);
                  _programar();
                },
                child: Text(_pausado ? 'Reanudar' : 'Pausar', style: const TextStyle(fontSize: 12)),
              ),
            ],
          ),
        ],
      ),
    );
  }
}
