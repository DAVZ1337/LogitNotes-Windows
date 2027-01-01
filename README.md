<div align="center">

[![LogitNotes para Windows](docs/images/portada.png)](https://github.com/DAVZ1337/LogitNotes-Windows/releases/latest)

# LogitNotes para Windows

Notas en Markdown, cifradas con tu contraseña y guardadas solo en tu PC.

<a href="https://github.com/DAVZ1337/LogitNotes-Windows/releases/latest"><img src="docs/images/descargar.png" width="290" alt="Descargar para Windows"></a>

Gratis y de código abierto · Windows 10 y 11 de 64 bits

[Página web](https://logitnotes.pages.dev/) · [LogitNotes para Android](https://github.com/DAVZ1337/LogitNotes) · [Discord](https://discord.gg/absdNhKpA) · [Privacidad](PRIVACY.md)

</div>

## Por qué LogitNotes

- **Solo tú puedes leerlas.** Notas, carpetas y adjuntos se cifran con AES-256-GCM, y la app se bloquea sola cuando no la usas.
- **Funciona sin internet.** No hay cuentas, anuncios ni rastreadores.
- **Escribes y ves el resultado.** El editor Markdown muestra la vista previa al lado, con tablas, listas de tareas y adjuntos.
- **Encuentras todo rápido.** Hay carpetas, etiquetas, notas fijadas, búsqueda y papelera.
- **Tus notas no quedan atrapadas.** Importas desde un ZIP y exportas a `.md` cuando quieras.
- **A tu gusto.** Tiene modo claro y oscuro, en español, inglés, francés, alemán, portugués e italiano.

## Conecta tus ideas

Escribe `[[Título de la nota]]` para enlazar dos notas. El grafo dibuja todas las conexiones, y los enlaces se actualizan solos si cambias un título.

![Grafo de notas en modo oscuro](docs/images/grafo.png)

## Pregunta a una IA por tus notas

Si quieres, una IA como Claude puede buscar y leer en las carpetas que marques. Viene apagado, no puede cambiar nada y solo funciona con LogitNotes abierto y desbloqueado.

![Ventana para conectar una IA, con las carpetas que puede leer](docs/images/ia.png)

1. Abre **Ajustes → Conectar una IA** y activa el interruptor.
2. Marca las carpetas que puede leer. Al principio no hay ninguna marcada.
3. Pulsa **Conectar con Claude**. Cierra Claude del todo y vuelve a abrirlo.
4. Pídele algo como «busca en mis notas lo del viaje».

**Lo que lee una IA en la nube sale de tu PC** y llega a la empresa que la ofrece.

<details>
<summary>Otras IA compatibles con MCP y detalles de seguridad</summary>

<br>

Para otra app compatible con MCP, pulsa **Copiar configuración para otra IA** y pégala en sus ajustes. El programa es `LogitNotes.exe` y el argumento, `--mcp`.

La IA no ve la papelera, los adjuntos ni las carpetas sin marcar. La app muestra lo último que ha leído.

LogitNotes no abre puertos ni se conecta a internet. Mientras está desbloqueado y con esto activado, cualquier programa de tu cuenta de Windows puede leer las carpetas marcadas.

</details>

## Instalación

1. Descarga el `.exe` de la [última versión](https://github.com/DAVZ1337/LogitNotes-Windows/releases/latest).
2. Ábrelo. El instalador aún no está firmado, así que Windows puede mostrar un aviso azul: pulsa **Más información → Ejecutar de todas formas**.
3. Elige tu contraseña y empieza a escribir.

No hace falta instalar Java. Para actualizar, abre el instalador nuevo: tus notas se conservan.

> [!IMPORTANT]
> Si olvidas la contraseña, las notas no se pueden recuperar. Haz copias cifradas `.logitbackup` de vez en cuando y guárdalas en otro sitio.

## Traer tus notas

<details>
<summary><b>Desde LogitNotes para Android</b></summary>

<br>

1. En Android, exporta las notas a ZIP.
2. Pasa el ZIP al PC y ábrelo desde **Ajustes → Importar notas (ZIP, .md o .txt)**.
3. Borra el ZIP: no está cifrado.

El ZIP de Android no indica a qué nota pertenece cada adjunto, así que llegan juntos en la nota «Adjuntos importados».

</details>

<details>
<summary><b>Desde Obsidian o cualquier otro ZIP</b></summary>

<br>

Se importan todas las notas `.md`, `.markdown` y `.txt` del ZIP, también las que están en subcarpetas. Cada una va a la carpeta que indique su cabecera o, si no tiene, a la carpeta del ZIP que la contiene.

Las imágenes y archivos enlazados se adjuntan a su nota; los que no usa ninguna llegan juntos en «Adjuntos importados». Repetir la importación no duplica notas.

</details>

## Atajos

| Tecla | Acción |
|---|---|
| `Ctrl+N` | Nueva nota |
| `Ctrl+F` | Buscar |
| `Ctrl+E` | Editor, dividido o vista previa |
| `Ctrl+B` / `Ctrl+I` | Negrita / cursiva |
| `Ctrl+G` | Grafo |
| `Ctrl+L` | Bloquear |

## Seguridad y datos

- La clave se protege con tu contraseña mediante PBKDF2, con 600 000 iteraciones.
- Los datos están en `%APPDATA%\LogitNotes`. La variable de entorno `LOGITNOTES_HOME` permite usar otra carpeta.
- Los ajustes (tema, idioma, tiempo de bloqueo y si se permite una IA) no se cifran.
- Desinstalar la app no borra la bóveda. Para empezar de cero, pulsa **He olvidado mi contraseña** en la pantalla de bloqueo.
- La app no recopila ni envía datos. Lee la [política de privacidad](PRIVACY.md).

## Para desarrolladores

Está hecha con Kotlin y Compose Desktop. Para compilarla hace falta JDK 17:

```powershell
.\gradlew.bat run
.\gradlew.bat test
.\gradlew.bat packageExe
```

El instalador queda en `build\compose\binaries\main\exe`. El diseño y el formato de los archivos están en [docs/superpowers/specs](docs/superpowers/specs/2026-12-29-logitnotes-windows-design.md).

¿Has encontrado un fallo o tienes una idea? [Cuéntalo aquí](https://github.com/DAVZ1337/LogitNotes-Windows/issues).

## Licencia

Copyright (C) 2026 DAVZ1337

LogitNotes para Windows es software libre bajo la [Licencia Pública General de GNU, versión 3](LICENSE) (GPL-3.0). Puedes usarlo, estudiarlo, modificarlo y compartirlo, pero si distribuyes una versión modificada tienes que publicar su código con esta misma licencia. Se ofrece sin ninguna garantía.
