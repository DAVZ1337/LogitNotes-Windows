# LogitNotes para Windows: diseño

**Intención:** escribir y consultar notas privadas en el PC, sin internet, con el aspecto de la app Android.

**Decidido por el autor:** repositorio propio, separado del de Android; bóveda independiente en el PC; copia cifrada para pasar notas entre dispositivos.

## Versión 1.0
- Bloqueo con contraseña (mínimo 8 caracteres) y bloqueo automático por inactividad.
- Tres columnas: carpetas y etiquetas, lista de notas, editor Markdown con vista previa.
- Búsqueda, notas fijadas, adjuntos, papelera, modo oscuro, seis idiomas.
- `Ctrl+N` nueva, `Ctrl+F` buscar, `Ctrl+L` bloquear, `Ctrl+E` cambiar de vista.
- Copia cifrada `.logitbackup`; importación del ZIP y los `.md` de Android; exportación a `.md`.
- Instalador `.exe`.

**Fuera de la 1.0:** PDFs, lienzo, escáner, Windows Hello, sincronización por WiFi.

**Nunca:** guardar notas sin cifrar en disco salvo exportación explícita, ni perder texto escrito.

## Enfoques considerados
- **Kotlin con Compose Desktop (elegido):** mismo lenguaje, paleta y formato de notas que Android.
- **Tauri:** instalador más pequeño, pero obliga a reescribir todo en Rust y web.
- **Electron:** rápido de hacer, pero más pesado y sin código en común.

## Formato en disco (`%APPDATA%\LogitNotes`)
- `vault.json`: sal, iteraciones (PBKDF2-HMAC-SHA256, 600 000) y clave de datos envuelta.
- `notes/<id>.enc`, `attachments/<id>.enc`, `folders.enc`: AES-256-GCM, `iv(12) + cifrado + tag(16)`. El tipo y el id van como datos autenticados.
- `ai.enc`: carpetas que puede leer una IA y lo último que leyó, con el mismo cifrado.
- `settings.json`: tema, idioma, minutos de bloqueo y si se permite una IA, sin cifrar.

## Formato `.logitbackup`
`"LOGITBK1"` · iteraciones (int32 big endian) · sal (16) · iv (12) · AES-256-GCM de un ZIP, con `logitnotes-backup-1` como datos autenticados. El ZIP contiene `backup.json` (`notes`, `folders`) y `attachments/<id>`. La clave sale de la contraseña de la copia con PBKDF2-HMAC-SHA256.

Al importar, gana la versión más reciente de cada nota; si sustituye a otra distinta, la anterior queda en la papelera.
