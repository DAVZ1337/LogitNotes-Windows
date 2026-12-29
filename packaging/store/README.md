# Publicar en la Microsoft Store

Para particulares, el registro y la firma del paquete son gratis ([Microsoft](https://learn.microsoft.com/en-us/windows/apps/publish/partner-center/open-a-developer-account)). Si en algún momento piden un pago, no sigas.

1. Entra en <https://storedeveloper.microsoft.com>, elige **Individual developer** y verifica tu identidad. Usa solo esa página: otras vías muestran el registro antiguo.
2. En Partner Center, reserva el nombre de la app y abre **Product identity**.
3. En GitHub, en **Settings → Secrets and variables → Actions → Variables**, crea:
   - `STORE_IDENTITY`: Package/Identity/Name
   - `STORE_PUBLISHER`: Package/Identity/Publisher
   - `STORE_PUBLISHER_NAME`: Package/Properties/PublisherDisplayName
   - `STORE_DISPLAY_NAME`: el nombre reservado
4. Lanza de nuevo el workflow **Build** y descarga el artefacto `Microsoft-Store`.
5. Sube el `.msix` a Partner Center. No hace falta firmarlo.

Partner Center pedirá justificar dos permisos:

- `runFullTrust`: es una aplicación de escritorio.
- `unvirtualizedResources`: guarda la bóveda en `%APPDATA%\LogitNotes` para que desinstalar la app no borre las notas del usuario.
