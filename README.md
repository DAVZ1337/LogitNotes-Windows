# LogitNotes para Windows

Notas privadas en Markdown, cifradas y sin conexión. Es la versión de escritorio de [LogitNotes para Android](https://github.com/DAVZ1337/LogitNotes), con su propio código y su propia bóveda.

![Editor de LogitNotes para Windows](docs/images/editor.png)

## Qué hace

- Cifra notas, carpetas y adjuntos con AES-256-GCM. La clave se protege con tu contraseña (PBKDF2, 600 000 iteraciones).
- Se bloquea sola tras un tiempo sin actividad.
- Editor Markdown con vista previa, carpetas, etiquetas, notas fijadas, búsqueda, adjuntos y papelera.
- Enlaces entre notas con `[[Título de la nota]]`, que se actualizan al renombrarla, y un grafo con todas las conexiones.
- Modo claro y oscuro. Español, inglés, francés, alemán, portugués e italiano.
- Copias cifradas `.logitbackup`, importación del ZIP de la app Android y exportación a `.md`.

**Si olvidas la contraseña, las notas no se pueden recuperar.** Guarda copias en otro sitio. Desinstalar la app no borra la bóveda: para empezar de cero, pulsa **He olvidado mi contraseña** en la pantalla de bloqueo.

## Atajos

| Tecla | Acción |
|---|---|
| `Ctrl+N` | Nueva nota |
| `Ctrl+F` | Buscar |
| `Ctrl+E` | Editor, dividido o vista previa |
| `Ctrl+B` / `Ctrl+I` | Negrita / cursiva |
| `Ctrl+G` | Grafo |
| `Ctrl+L` | Bloquear |

## Traer las notas del móvil

1. En Android, exporta las notas a ZIP.
2. Pasa el ZIP al PC y ábrelo desde **Ajustes → Importar .md o ZIP de Android**.
3. Borra el ZIP: no está cifrado.

El ZIP no indica a qué nota pertenece cada adjunto, así que llegan juntos en la nota «Adjuntos importados».

## Dónde están los datos

En `%APPDATA%\LogitNotes`. La variable de entorno `LOGITNOTES_HOME` permite usar otra carpeta. Los ajustes (tema, idioma y tiempo de bloqueo) no se cifran.

## Compilar

Hace falta JDK 17.

```powershell
.\gradlew.bat run
.\gradlew.bat test
.\gradlew.bat packageExe
```

El instalador queda en `build\compose\binaries\main\exe`.

El diseño y el formato de los archivos están en [docs/superpowers/specs](docs/superpowers/specs/2026-12-29-logitnotes-windows-design.md).

## Privacidad

La app no recopila ni envía datos. Lee la [política de privacidad](PRIVACY.md).

## Licencia

Copyright (C) 2026 DAVZ1337

LogitNotes para Windows es software libre bajo la [Licencia Pública General de GNU, versión 3](LICENSE) (GPL-3.0). Puedes usarlo, estudiarlo, modificarlo y compartirlo, pero si distribuyes una versión modificada tienes que publicar su código con esta misma licencia. Se ofrece sin ninguna garantía.
