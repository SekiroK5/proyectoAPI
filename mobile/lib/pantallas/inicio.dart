import 'dart:async';

import 'package:flutter/material.dart';

import '../sesion/sesion.dart';

import '../ui/dependencias.dart';
import '../ui/navegacion.dart';
import 'catalogo.dart';
import 'cuenta.dart';
import 'historial.dart';

/// Pantalla principal: barra inferior en telefonos y riel lateral en tabletas o pantallas anchas.
class PantallaInicio extends StatelessWidget {
  const PantallaInicio({super.key});

  static const _destinos = [
    (Icons.storefront_outlined, Icons.storefront, 'Catálogo'),
    (Icons.receipt_long_outlined, Icons.receipt_long, 'Historial'),
    (Icons.account_balance_wallet_outlined, Icons.account_balance_wallet, 'Mi cuenta'),
  ];

  @override
  Widget build(BuildContext context) {
    final sesion = Dependencias.of(context).sesion;
    return ValueListenableBuilder<Seccion>(
      valueListenable: seccionActual,
      builder: (context, seccion, _) {
        final indice = seccion.index;
        final cuerpo = switch (seccion) {
          Seccion.catalogo => const PantallaCatalogo(),
          Seccion.historial => const PantallaHistorial(),
          Seccion.cuenta => const PantallaCuenta(),
        };
        void elegir(int i) => seccionActual.value = Seccion.values[i];

        return LayoutBuilder(builder: (context, medidas) {
          final ancho = medidas.maxWidth >= 720;
          return Scaffold(
            appBar: AppBar(
              title: Text(_destinos[indice].$3),
              actions: [
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 8),
                  child: Center(child: Text(sesion.nombreUsuario ?? '')),
                ),
                IconButton(icon: const Icon(Icons.logout), tooltip: 'Cerrar sesión', onPressed: () => sesion.cerrar()),
              ],
            ),
            body: Column(children: [
              _AvisoSesion(sesion: sesion),
              Expanded(child: ancho
                ? Row(
                    children: [
                      NavigationRail(
                        selectedIndex: indice,
                        onDestinationSelected: elegir,
                        labelType: NavigationRailLabelType.all,
                        destinations: [
                          for (final (icono, activo, texto) in _destinos)
                            NavigationRailDestination(icon: Icon(icono), selectedIcon: Icon(activo), label: Text(texto)),
                        ],
                      ),
                      const VerticalDivider(width: 1),
                      Expanded(child: KeyedSubtree(key: ValueKey(seccion), child: cuerpo)),
                    ],
                  )
                : KeyedSubtree(key: ValueKey(seccion), child: cuerpo)),
            ]),
            bottomNavigationBar: ancho
                ? null
                : NavigationBar(
                    selectedIndex: indice,
                    onDestinationSelected: elegir,
                    destinations: [
                      for (final (icono, activo, texto) in _destinos)
                        NavigationDestination(icon: Icon(icono), selectedIcon: Icon(activo), label: texto),
                    ],
                  ),
          );
        });
      },
    );
  }
}

/// Aviso 60 s antes de que venza la sesion: "Seguir conectado" la renueva; si no hay respuesta se cierra.
class _AvisoSesion extends StatefulWidget {
  const _AvisoSesion({required this.sesion});

  final Sesion sesion;

  @override
  State<_AvisoSesion> createState() => _AvisoSesionState();
}

class _AvisoSesionState extends State<_AvisoSesion> {
  Timer? _reloj;

  @override
  void dispose() {
    _reloj?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<bool>(
      valueListenable: widget.sesion.porVencer,
      builder: (context, porVencer, _) {
        if (!porVencer) {
          _reloj?.cancel();
          _reloj = null;
          return const SizedBox.shrink();
        }
        _reloj ??= Timer.periodic(const Duration(seconds: 1), (_) {
          if (mounted) setState(() {});
        });
        final expira = widget.sesion.expira;
        final segundos = expira == null ? 0 : expira.difference(DateTime.now()).inSeconds.clamp(0, 60);
        return MaterialBanner(
          key: const Key('aviso-sesion'),
          leading: const Icon(Icons.timer_outlined, color: Colors.orange),
          content: Text('Su sesión está por vencer. Se cerrará en $segundos s si no hay actividad.'),
          actions: [
            TextButton(onPressed: () => widget.sesion.cerrar(), child: const Text('Cerrar sesión')),
            FilledButton(onPressed: () => widget.sesion.seguirConectado(), child: const Text('Seguir conectado')),
          ],
        );
      },
    );
  }
}
