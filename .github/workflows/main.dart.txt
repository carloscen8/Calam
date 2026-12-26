import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() => runApp(MaterialApp(
    theme: ThemeData(colorSchemeSeed: const Color(0xFF1F6F78)),
    darkTheme: ThemeData(colorSchemeSeed: const Color(0xFF1F6F78), brightness: Brightness.dark),
    home: const Home()));

class Home extends StatefulWidget {
  const Home({super.key});
  @override
  State<Home> createState() => _HomeState();
}

class _HomeState extends State<Home> with WidgetsBindingObserver {
  static const audio = MethodChannel('calma/audio');
  Timer? timer;
  bool on = false;
  String type = 'Sin medir', error = '';
  double level = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  // Este prototipo solo funciona con la app abierta.
  @override
  void didChangeAppLifecycleState(AppLifecycleState s) {
    if (s == AppLifecycleState.paused) stop();
  }

  Future<void> start() async {
    try {
      await audio.invokeMethod('start');
      timer = Timer.periodic(const Duration(milliseconds: 500), (_) async {
        final m = await audio.invokeMapMethod<String, dynamic>('status');
        if (m != null && mounted) {
          setState(() {
            type = m['type'];
            level = m['level'];
          });
        }
      });
      setState(() { on = true; error = ''; });
    } on PlatformException catch (e) {
      setState(() => error = e.message ?? 'No se pudo iniciar');
    }
  }

  Future<void> stop() async {
    timer?.cancel();
    await audio.invokeMethod('stop');
    if (mounted) setState(() { on = false; level = 0; type = 'Sin medir'; });
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Calma')),
        body: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const Text('Ponte los audífonos y activa su ANC antes de empezar.'),
            const Spacer(),
            Text(type, textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.displaySmall),
            const SizedBox(height: 24),
            LinearProgressIndicator(value: level, minHeight: 12),
            const Spacer(),
            Text(error),
            FilledButton(
                onPressed: on ? stop : start,
                child: Text(on ? 'Detener' : 'Empezar')),
          ]),
        ),
      );
}
