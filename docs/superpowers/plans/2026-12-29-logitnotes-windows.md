# Plan de LogitNotes para Windows

**Objetivo:** app de escritorio cifrada con el alcance de la 1.0. **Diseño:** `../specs/2026-12-29-logitnotes-windows-design.md`.

**Piezas:** `core/` no depende de la interfaz y lleva las pruebas; `ui/AppState` es la única fuente de verdad en memoria y escribe los cambios; las pantallas solo leen y llaman a `AppState`.

- [x] `core/Crypto`, `core/VaultStore`: crear, abrir, cambiar contraseña, guardar. Pruebas: ida y vuelta, contraseña errónea, archivos intercambiados, nada legible en disco.
- [x] `core/Backup`, `core/MarkdownFiles`: copia cifrada, ZIP de Android, exportación. Pruebas: ida y vuelta, archivo alterado, títulos repetidos.
- [x] `ui/AppState`: edición, guardado, fusión y papelera. Pruebas: fusión sin pérdida, adjuntos compartidos.
- [x] Pantallas, idiomas e icono.
- [x] Comprobar la app abierta en Windows.
- [x] Instalador y workflow de GitHub Actions.

**Casos con más riesgo:** dos ventanas a la vez, cierre justo después de escribir, archivo dañado en la bóveda, disco lleno, copia con contraseña equivocada.
