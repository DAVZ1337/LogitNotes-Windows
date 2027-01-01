# Conectar una IA (MCP): diseño

**Intención:** que una IA como Claude pueda usar las notas como contexto, sin perder el control sobre ellas.

**Decidido por el autor:** solo lectura, integrado en la propia app y fácil de activar.

## Qué ve la persona
En **Ajustes → Conectar una IA**: un interruptor (apagado de serie), las carpetas que la IA puede leer (ninguna de serie), un botón que configura Claude, otro que copia la configuración para otras apps y la lista de lo último que leyó la IA.

## Reglas
- Solo hay herramientas de lectura: `list_folders`, `list_notes`, `search_notes`, `read_note` y `related_notes`.
- Solo responde con la app abierta y desbloqueada. Usarlo no retrasa el bloqueo automático.
- La papelera, los adjuntos y las carpetas no marcadas no existen para la IA. Un enlace a una nota no compartida se ve igual que un enlace a una nota que no existe.
- La app no abre puertos ni se conecta a internet. Lo que lee una IA en la nube sí sale del PC, y la pantalla lo dice.
- Las carpetas permitidas y el registro de lecturas se guardan cifrados (`ai.enc`), porque contienen nombres y títulos.

## Cómo funciona
`LogitNotes.exe --mcp` habla MCP por la entrada y salida estándar. En cada consulta se conecta a la app abierta por un socket local (`%USERPROFILE%\.logitnotes\mcp.sock`), que solo existe con el interruptor encendido. Está fuera de `%APPDATA%` porque Windows da a las apps de la Store, como Claude, una vista propia de esa carpeta.

Admite la especificación 2026-07-28 y las anteriores, que empiezan con `initialize`.

## Enfoques considerados
- **El mismo ejecutable como puente (elegido):** nada más que instalar, sin puertos y sin dar la contraseña a nadie.
- **Servidor HTTP en la app:** abre un puerto, necesita un token y Claude Desktop no lo admite en su archivo de configuración.
- **Programa aparte en Rust:** habría que repetir el cifrado y darle la contraseña.

**Fuera de esta versión:** crear, editar o borrar notas, adjuntos, recursos y prompts de MCP.
