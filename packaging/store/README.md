# Publicar en la Microsoft Store

Para particulares, el registro y la firma del paquete son gratis ([Microsoft](https://learn.microsoft.com/en-us/windows/apps/publish/partner-center/open-a-developer-account)). Si en algún momento piden un pago, no sigas.

En Partner Center, abre **LogitNotes** e inicia un envío. Copia cada apartado de aquí.

## Paquetes
Sube el `.msix`. No hace falta firmarlo: lo firma la Store. GitHub lo genera en cada compilación (artefacto `Microsoft-Store`), y en un PC se crea con `gradlew createDistributable` y `packaging/store/msix.ps1`.

## Precio y disponibilidad
Precio: **Gratis**.

## Propiedades
- Categoría: **Productividad**.
- ¿Recopila información personal?: **No**.
- Política de privacidad: `https://github.com/DAVZ1337/LogitNotes-Windows/blob/main/PRIVACY.md`
- Sitio web: `https://github.com/DAVZ1337/LogitNotes-Windows`
- Soporte: `https://github.com/DAVZ1337/LogitNotes-Windows/issues`

## Clasificación por edades
Contesta el cuestionario con la verdad. La app no tiene violencia, compras, publicidad, chat ni contenido compartido entre usuarios.

## Funcionalidades restringidas
**runFullTrust**

> LogitNotes is a classic desktop application (Kotlin and Java runtime) packaged as MSIX. It needs full trust to run as a Win32 process.

**unvirtualizedResources**

> LogitNotes keeps the user's encrypted notes in %APPDATA%\LogitNotes. Without this capability those files would be virtualized and deleted when the app is uninstalled, so users could permanently lose their notes. It also lets the Store version open the same vault as the version downloaded from our website. The app only writes to its own folder and does not use registry virtualization settings.

## Notas para la certificación
> No account or internet connection is needed. On first launch, choose any password of at least 8 characters to create a local vault. Use the + button or Ctrl+N to create a note.

## Ficha en español
**Descripción breve**

> Notas privadas en Markdown, cifradas y sin conexión.

**Descripción**

> LogitNotes guarda tus notas cifradas en tu PC. Sin cuentas, sin publicidad y sin enviar nada a internet.
>
> Escribe en Markdown y mira el resultado al lado mientras escribes. Ordena con carpetas y etiquetas, fija lo importante y encuentra cualquier nota al momento.
>
> Tus notas y adjuntos se cifran con AES-256 y se abren solo con tu contraseña. Si te alejas del PC, la app se bloquea sola.
>
> Puedes crear copias cifradas, importar las notas que exportas desde LogitNotes para Android y exportar a archivos .md cuando quieras.
>
> Importante: si olvidas la contraseña, nadie puede recuperar tus notas.
>
> LogitNotes es software libre con licencia GPL 3.0.

**Características**
- Cifrado AES-256 de notas y adjuntos
- Bloqueo automático por inactividad
- Editor Markdown con vista previa
- Carpetas, etiquetas, notas fijadas y papelera
- Copias de seguridad cifradas
- Modo oscuro
- Español, inglés, francés, alemán, portugués e italiano

**Términos de búsqueda:** notas, markdown, notas cifradas, privacidad, notas seguras, sin conexión

## Ficha en inglés
**Short description**

> Private, encrypted, offline Markdown notes.

**Description**

> LogitNotes keeps your notes encrypted on your PC. No accounts, no ads, and nothing sent to the internet.
>
> Write in Markdown and see the result alongside as you type. Organise with folders and tags, pin what matters and find any note right away.
>
> Your notes and attachments are encrypted with AES-256 and open only with your password. If you step away, the app locks itself.
>
> Create encrypted backups, import the notes you export from LogitNotes for Android, and export to .md files whenever you want.
>
> Important: if you forget your password, nobody can recover your notes.
>
> LogitNotes is free software under the GPL 3.0 license.

**Features**
- AES-256 encryption for notes and attachments
- Automatic lock when idle
- Markdown editor with live preview
- Folders, tags, pinned notes and trash
- Encrypted backups
- Dark mode
- English, Spanish, French, German, Portuguese and Italian

**Search terms:** notes, markdown, encrypted notes, privacy, secure notes, offline

## Capturas
Las crean las pruebas (`gradlew test`) en `build/screenshots`, a 1600 × 900.
