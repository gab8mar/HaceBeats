# HaceBeats

Estudio de Producción Musical gratuito y ligero para dispositivos Android (API 26+), inspirado en **FL Studio** con estética oscura tipo **Matrix** (`#050806`, `#00E65B` / `#16A34A`, `#FFFFFF`) y logo vectorial de teclado piano MIDI con botón Play centrado.

## Stack Tecnológico (RFD-001)
- **UI:** Kotlin + Jetpack Compose (tema Matrix, baja sobrecarga de RAM/batería)
- **Audio en Tiempo Real:** C++17 + Google Oboe (`AAudio` / `OpenSL ES`) vía CMake/NDK
- **Instrumentos MIDI / SoundFonts:** Motor C++ compatible con SoundFonts (`SF2`/`SF3`) y muestras WAV
- **Persistencia Local:** Room (SQLite) + almacenamiento privado y `Music/HaceBeats`
- **Exportación:** Renderizado *offline* a MP3 (LAME) y compartir directo con `FileProvider` / WhatsApp

## Flujo de Ramas (Git Flow Simplificado)
- `main` — Versiones estables compilables listas para release
- `develop` — Rama de integración continua entre fases aprobadas
- `ftr/fase-N-*` — Ramas de funcionalidad por fase (nacen desde `develop`)

### Plan de Fases
1. `ftr/fase-1-ui-matrix` — Repositorio, Tema Matrix, Logo MIDI+Play y Navegación de 5 pantallas
2. `ftr/fase-2-oboe-audio` — Motor Oboe C++ y Síntesis MIDI/SoundFont
3. `ftr/fase-3-daw-core` — Step Sequencer, Piano Roll, Timeline Multipista y Room
4. `ftr/fase-4-vocal-midi` — Grabación Vocal, Efectos DSP, Tarareo a MIDI (YIN) y Voz Sintética
5. `ftr/fase-5-remix-cloud` — Deformación de Pista para Remix y Catálogo Gratuito en Nube
6. `ftr/fase-6-mp3-export` — Exportación MP3 (LAME), WhatsApp y Optimización en Gama Baja
