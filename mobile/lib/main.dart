import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'api/api_cliente.dart';
import 'api/servicios.dart';
import 'pantallas/inicio.dart';
import 'pantallas/login.dart';
import 'sesion/sesion.dart';
import 'ui/dependencias.dart';
import 'ui/comunes.dart';
import 'ui/navegacion.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('es_MX');
  final sesion = Sesion(Servicios(ApiCliente()));
  // Al cerrar sesion, el siguiente usuario empieza en el catalogo
  sesion.addListener(() {
    if (!sesion.activa) seccionActual.value = Seccion.catalogo;
  });
  runApp(PagoraApp(sesion: sesion));
  await sesion.cargar();
}

class PagoraApp extends StatelessWidget {
  const PagoraApp({super.key, required this.sesion});

  final Sesion sesion;

  /// Tema con la identidad de Pagora: verde esmeralda, acento lima y tinta oscura (igual que la web).
  ThemeData _tema(Brightness brillo) {
    final claro = brillo == Brightness.light;
    final colores = ColorScheme.fromSeed(seedColor: colorPrimario, brightness: brillo).copyWith(
      primary: claro ? colorPrimario : const Color(0xFF3FD29D),
      onPrimary: claro ? Colors.white : const Color(0xFF06231B),
      secondaryContainer: colorAcento,
      onSecondaryContainer: colorTinta,
      surface: claro ? Colors.white : const Color(0xFF0F1C19),
    );
    final redondeado = RoundedRectangleBorder(borderRadius: BorderRadius.circular(14));
    WidgetStateProperty<T> segun<T>(T elegido, T normal) =>
        WidgetStateProperty.resolveWith((estados) => estados.contains(WidgetState.selected) ? elegido : normal);
    return ThemeData(
      colorScheme: colores,
      scaffoldBackgroundColor: claro ? const Color(0xFFF3F6F4) : const Color(0xFF08110F),
      appBarTheme: AppBarTheme(
        backgroundColor: Colors.transparent,
        surfaceTintColor: Colors.transparent,
        titleTextStyle: TextStyle(fontSize: 22, fontWeight: FontWeight.w800, letterSpacing: -0.5, color: colores.onSurface),
      ),
      cardTheme: CardThemeData(
        elevation: 0,
        color: colores.surface,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: BorderSide(color: colores.outlineVariant.withValues(alpha: 0.6)),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: claro ? const Color(0xFFF2F6F4) : const Color(0xFF142622),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: BorderSide(color: colores.outlineVariant.withValues(alpha: 0.6)),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52), shape: redondeado,
            textStyle: const TextStyle(fontWeight: FontWeight.w700, fontSize: 16)),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(50), shape: redondeado),
      ),
      chipTheme: ChipThemeData(shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(999))),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: colorTinta,
        indicatorColor: colorAcento,
        iconTheme: segun(const IconThemeData(color: colorTinta), const IconThemeData(color: colorTintaTenue)),
        labelTextStyle: segun(
          const TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: Colors.white),
          const TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: colorTintaTenue),
        ),
      ),
      navigationRailTheme: const NavigationRailThemeData(
        backgroundColor: colorTinta,
        indicatorColor: colorAcento,
        selectedIconTheme: IconThemeData(color: colorTinta),
        unselectedIconTheme: IconThemeData(color: colorTintaTenue),
        selectedLabelTextStyle: TextStyle(color: Colors.white, fontWeight: FontWeight.w700),
        unselectedLabelTextStyle: TextStyle(color: colorTintaTenue),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Dependencias(
      sesion: sesion,
      child: MaterialApp(
        title: nombreApp,
        debugShowCheckedModeBanner: false,
        theme: _tema(Brightness.light),
        darkTheme: _tema(Brightness.dark),
        locale: const Locale('es', 'MX'),
        supportedLocales: const [Locale('es', 'MX'), Locale('en')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        home: ListenableBuilder(
          listenable: sesion,
          builder: (context, _) {
            if (sesion.cargando) return const Scaffold(body: Center(child: CircularProgressIndicator()));
            return sesion.activa ? const PantallaInicio() : const PantallaLogin();
          },
        ),
      ),
    );
  }
}
