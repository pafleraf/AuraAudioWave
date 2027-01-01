# Aura AudioWave

Aplicación universal de **solo audio** para **Android (móvil/tablet)** y **Google TV**, inspirada en [AuraTubeMac](https://github.com/pafleraf/AuraTubeMac) y [AuraTube Web](https://github.com/pafleraf/auratube-reproductor-de-audio).

## Características planeadas por fases

- **Fase 1 (completada):** Núcleo multiplataforma `:core` portado desde `AuraTubeCore` (modelos, reglas de cola/listas/historial/canales, extractor de IDs de YouTube, copias de seguridad JSON v2 100 % compatibles con AuraTube Mac/Web, almacenamiento atómico), base UI siguiendo las últimas guías de Google (**Material 3 Expressive 1.5.0** en móvil/tablet con `NavigationSuiteScaffold`, `LinearWavyProgressIndicator`, `MotionScheme.expressive()` y Material You; **Compose for TV 1.1.0** en Google TV con `ModalNavigationDrawer`, `focusRestorer` y márgenes seguros *10-foot*) y CI en GitHub Actions.
- **Fase 2 (completada):** Motor de solo audio en segundo plano con **AndroidX Media3 `1.10.2`** (`AuraPlaybackService` / `MediaSessionService`, foco de audio, desconexión Bluetooth, pistas de vídeo deshabilitadas incluso en directos HLS), extracción nativa de audio y búsqueda de YouTube sin servidor con **NewPipeExtractor `v0.27.3`** (con caché de streams y renovación automática al caducar), compresor dinámico **DSP `DynamicsProcessing`** en tiempo real (Suave, Normalizado, Estudio/Noche), paleta ambiental extraída de carátulas, control de velocidad (`0.5x`–`2.0x`) y temporizador de apagado con fundido de 5 segundos.
- **Fase 3 (completada):** Experiencia adaptativa completa — mini-reproductor flotante expresivo y **Modo Enfoque** con aura pulsante en Android móvil/tablet (**Material 3 Expressive 1.5.0**), **Modo Salón** a pantalla completa con reloj y aura ambiental en Google TV (**Compose for TV 1.1.0**), búsqueda sin acentos y reordenación de la cola, y servidor local Wi-Fi con **código QR** (`LocalTransferServer`) para enviar enlaces de YouTube o importar backups JSON v2 desde móvil/Mac a la TV.
- **Fase 4:** Biblioteca completa, suscripciones a canales, gráfica de escucha de 7 días e importación/exportación de copias de seguridad JSON v2 (incluyendo transferencia rápida por red local/QR en TV).
- **Fase 5:** Explorador integrado de **Zophar's Domain Music** y motor nativo para música retro `.vgm` / `.vgz`.

## Arquitectura

```text
AuraAudioWave/
├── core/        # Módulo Kotlin/JVM puro sin dependencias de Android (100% testeable)
└── app/         # App universal Android + Google TV (Compose + Compose for TV + Media3)
```

## Compilación y tests

```bash
./gradlew :core:test
./gradlew :app:assembleDebug
```
