# Aura AudioWave

Aplicación universal de **solo audio** para **Android (móvil/tablet)** y **Google TV**, inspirada en [AuraTubeMac](https://github.com/pafleraf/AuraTubeMac) y [AuraTube Web](https://github.com/pafleraf/auratube-reproductor-de-audio).

## Características planeadas por fases

- **Fase 1 (completada):** Núcleo multiplataforma `:core` portado desde `AuraTubeCore` (modelos, reglas de cola/listas/historial/canales, extractor de IDs de YouTube, copias de seguridad JSON v2 100 % compatibles con AuraTube Mac/Web, almacenamiento atómico), base UI siguiendo las últimas guías de Google (**Material 3 Expressive 1.5.0** en móvil/tablet con `NavigationSuiteScaffold`, `LinearWavyProgressIndicator`, `MotionScheme.expressive()` y Material You; **Compose for TV 1.1.0** en Google TV con `ModalNavigationDrawer`, `focusRestorer` y márgenes seguros *10-foot*) y CI en GitHub Actions.
- **Fase 2:** Motor de audio en segundo plano con AndroidX Media3 (`MediaSessionService`), extracción de audio de YouTube sin servidor con **NewPipeExtractor** (incluyendo búsqueda integrada) y compresor dinámico DSP en tiempo real (`DynamicsProcessing`).
- **Fase 3:** Interfaz adaptativa completa — Material 3 táctil en móvil/tablet y Compose for TV (*10-foot* D-pad + pantalla *En reproducción* ambiental) en Google TV.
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
