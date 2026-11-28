import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../api/modelos.dart';
import '../ui/comunes.dart';
import '../ui/dependencias.dart';

/// Datos de la cuenta de 16 digitos, saldo y deposito (confirmado con el segundo factor).
class PantallaCuenta extends StatefulWidget {
  const PantallaCuenta({super.key});

  @override
  State<PantallaCuenta> createState() => _PantallaCuentaState();
}

class _PantallaCuentaState extends State<PantallaCuenta> {
  final _form = GlobalKey<FormState>();
  final _monto = TextEditingController();
  final _codigo = TextEditingController();

  Cuenta? _cuenta;
  String? _error;
  String? _errorDeposito;
  String? _exito;
  bool _depositando = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_cuenta == null && _error == null) _cargar();
  }

  @override
  void dispose() {
    _monto.dispose();
    _codigo.dispose();
    super.dispose();
  }

  Future<void> _cargar() async {
    final dependencias = Dependencias.of(context);
    try {
      final r = await dependencias.servicios.cuenta(dependencias.sesion.numeroCuenta!);
      if (mounted) setState(() => _cuenta = r.datos);
    } catch (e) {
      if (mounted) setState(() => _error = mensajeDeError(e));
    }
  }

  Future<void> _depositar() async {
    setState(() {
      _errorDeposito = null;
      _exito = null;
    });
    if (!_form.currentState!.validate()) return;
    final dependencias = Dependencias.of(context);
    setState(() => _depositando = true);
    try {
      final mensaje = await dependencias.servicios.depositar(
        dependencias.sesion.numeroCuenta!,
        double.parse(_monto.text.trim()),
        _codigo.text,
      );
      _monto.clear();
      setState(() => _exito = mensaje);
      await _cargar();
    } catch (e) {
      setState(() => _errorDeposito = mensajeDeError(e));
    } finally {
      _codigo.clear();
      if (mounted) setState(() => _depositando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final sesion = Dependencias.of(context).sesion;
    return RefreshIndicator(
      onRefresh: _cargar,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 640),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Container(
                    decoration: BoxDecoration(gradient: degradadoMarca, borderRadius: BorderRadius.circular(24)),
                    child: Padding(
                      padding: const EdgeInsets.all(22),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'Hola, ${sesion.nombreUsuario ?? ''}',
                            style: const TextStyle(color: colorAcento, fontWeight: FontWeight.w700),
                          ),
                          const SizedBox(height: 12),
                          const Text('Cuenta', style: TextStyle(color: colorTintaTenue)),
                          SelectableText(
                            agruparCuenta(sesion.numeroCuenta),
                            style: TextStyle(fontFamily: 'monospace', fontSize: 18, color: Colors.white),
                          ),
                          const SizedBox(height: 12),
                          const Text('Saldo disponible', style: TextStyle(color: colorTintaTenue)),
                          if (_error != null)
                            Aviso(_error!, tipo: TipoAviso.error)
                          else if (_cuenta == null)
                            const LinearProgressIndicator()
                          else
                            Text(
                              dinero(_cuenta!.saldo),
                              key: const Key('saldo'),
                              style: Theme.of(context).textTheme.headlineMedium
                                  ?.copyWith(fontWeight: FontWeight.w800, color: colorAcento),
                            ),
                        ],
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Form(
                        key: _form,
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Text('Depositar a mi cuenta', style: Theme.of(context).textTheme.titleMedium),
                            const SizedBox(height: 8),
                            TextFormField(
                              controller: _monto,
                              keyboardType: const TextInputType.numberWithOptions(decimal: true),
                              inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9.]'))],
                              decoration: InputDecoration(
                                labelText: 'Importe',
                                prefixText: r'$ ',
                                helperMaxLines: 2,
                                helperText: _cuenta?.disponibleParaDepositar == null
                                    ? null
                                    : 'Este mes puede depositar hasta ${dinero(_cuenta!.disponibleParaDepositar)} '
                                          '(gana ${dinero(_cuenta!.limiteDeposito)} al mes'
                                          '${(_cuenta!.depositadoEnElMes ?? 0) > 0 ? ' y ya depositó ${dinero(_cuenta!.depositadoEnElMes)}' : ''}).',
                              ),
                              autovalidateMode: AutovalidateMode.onUserInteraction,
                              validator: (v) {
                                final texto = (v ?? '').trim();
                                if (!RegExp(r'^\d{1,10}(\.\d{1,2})?$').hasMatch(texto) || double.parse(texto) <= 0) {
                                  return 'Importe válido, máximo 2 decimales.';
                                }
                                final disponible = _cuenta?.disponibleParaDepositar;
                                if (disponible != null && double.parse(texto) > disponible) {
                                  return 'No puede depositar más de lo que gana. Este mes le quedan ${dinero(disponible)}.';
                                }
                                return null;
                              },
                            ),
                            const SizedBox(height: 8),
                            CampoCodigo(
                              controlador: _codigo,
                              etiqueta: 'Código de autorización (app o correo)',
                              habilitado: !_depositando,
                            ),
                            CodigoPorCorreo(habilitado: !_depositando),
                            const SizedBox(height: 12),
                            if (_errorDeposito != null) ...[
                              Aviso(_errorDeposito!, tipo: TipoAviso.error),
                              const SizedBox(height: 12),
                            ],
                            if (_exito != null) ...[Aviso(_exito!, tipo: TipoAviso.exito), const SizedBox(height: 12)],
                            FilledButton(
                              onPressed: _depositando ? null : _depositar,
                              child: Text(_depositando ? 'Depositando…' : 'Depositar'),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    icon: const Icon(Icons.logout),
                    label: const Text('Cerrar sesión'),
                    onPressed: () => sesion.cerrar(),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
