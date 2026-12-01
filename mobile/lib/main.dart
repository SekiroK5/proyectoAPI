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
  runApp(CobaltoApp(sesion: sesion));
  await sesion.cargar();
}

class CobaltoApp extends StatelessWidget {
  const CobaltoApp({super.key, required this.sesion});

  final Sesion sesion;

  /// Tema con la identidad de Cobalto (igual que la web): azul cobalto, azul marino y superficies claras
  /// con bordes finos.
  ThemeData _tema(Brightness brillo) {
    final claro = brillo == Brightness.light;
    final borde = claro ? colorBorde : const Color(0xFF1D2D4A);
    final colores = ColorScheme.fromSeed(seedColor: colorPrimario, brightness: brillo).copyWith(
      primary: claro ? colorPrimario : const Color(0xFF5B84FF),
      onPrimary: claro ? Colors.white : const Color(0xFF06122B),
      primaryContainer: claro ? const Color(0xFFEBF0FE) : const Color(0xFF15264A),
      onPrimaryContainer: claro ? colorPrimarioOscuro : const Color(0xFFC9D6FF),
      secondaryContainer: claro ? const Color(0xFFEBF0FE) : const Color(0xFF15264A),
      onSecondaryContainer: claro ? colorPrimarioOscuro : const Color(0xFFC9D6FF),
      surface: claro ? Colors.white : const Color(0xFF0E1A2F),
      onSurface: claro ? colorTinta : const Color(0xFFE8EEF8),
      onSurfaceVariant: claro ? colorTenue : const Color(0xFF98A8C3),
      outlineVariant: borde,
    );
    final redondeado = RoundedRectangleBorder(borderRadius: BorderRadius.circular(10));
    WidgetStateProperty<T> segun<T>(T elegido, T normal) =>
        WidgetStateProperty.resolveWith((estados) => estados.contains(WidgetState.selected) ? elegido : normal);
    OutlineInputBorder contorno(Color color, [double ancho = 1]) =>
        OutlineInputBorder(borderRadius: BorderRadius.circular(10), borderSide: BorderSide(color: color, width: ancho));
    return ThemeData(
      colorScheme: colores,
      scaffoldBackgroundColor: claro ? colorFondo : const Color(0xFF070F1E),
      dividerColor: borde,
      appBarTheme: AppBarTheme(
        backgroundColor: colores.surface,
        surfaceTintColor: Colors.transparent,
        shape: Border(bottom: BorderSide(color: borde)),
        titleTextStyle: TextStyle(fontSize: 20, fontWeight: FontWeight.w700, letterSpacing: -0.3, color: colores.onSurface),
      ),
      cardTheme: CardThemeData(
        elevation: 0,
        color: colores.surface,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16), side: BorderSide(color: borde)),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: colores.surface,
        border: contorno(claro ? const Color(0xFFCBD4E3) : const Color(0xFF2B3F63)),
        enabledBorder: contorno(claro ? const Color(0xFFCBD4E3) : const Color(0xFF2B3F63)),
        focusedBorder: contorno(colores.primary, 1.6),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(50), shape: redondeado,
            textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 16)),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(minimumSize: const Size.fromHeight(48), shape: redondeado, side: BorderSide(color: borde)),
      ),
      chipTheme: ChipThemeData(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(999)),
        side: BorderSide(color: claro ? const Color(0xFFCBD4E3) : const Color(0xFF2B3F63)),
        selectedColor: claro ? colorTinta : colores.primary,
        secondaryLabelStyle: TextStyle(color: claro ? Colors.white : colores.onPrimary, fontWeight: FontWeight.w600),
        checkmarkColor: claro ? Colors.white : colores.onPrimary,
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: colores.surface,
        surfaceTintColor: Colors.transparent,
        indicatorColor: colores.primaryContainer,
        iconTheme: segun(IconThemeData(color: colores.primary), IconThemeData(color: colores.onSurfaceVariant)),
        labelTextStyle: segun(
          TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: colores.primary),
          TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: colores.onSurfaceVariant),
        ),
      ),
      navigationRailTheme: NavigationRailThemeData(
        backgroundColor: colores.surface,
        indicatorColor: colores.primaryContainer,
        selectedIconTheme: IconThemeData(color: colores.primary),
        unselectedIconTheme: IconThemeData(color: colores.onSurfaceVariant),
        selectedLabelTextStyle: TextStyle(color: colores.primary, fontWeight: FontWeight.w600),
        unselectedLabelTextStyle: TextStyle(color: colores.onSurfaceVariant),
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
