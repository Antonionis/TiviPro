# Configuración de Google Drive API (Google Cloud Console)

Para habilitar la sincronización de copias de seguridad en la carpeta oculta de Google Drive (`appDataFolder`), sigue estos pasos en Google Cloud Console:

1. **Crear o Seleccionar un Proyecto**:
   - Entra en [Google Cloud Console](https://console.cloud.google.com/).
   - Crea un nuevo proyecto (ej. `TiviPro Cloud Backup`).

2. **Habilitar Google Drive API**:
   - En el menú de navegación, ve a **APIs y servicios > Biblioteca**.
   - Busca **Google Drive API** y haz clic en **Habilitar**.

3. **Configurar la Pantalla de Consentimiento OAuth**:
   - Ve a **APIs y servicios > Pantalla de consentimiento OAuth**.
   - Selecciona **Externo** (o Interno si es para Workspace) y pulsa *Crear*.
   - Rellena el nombre de la app (`TiviPro`), correo de asistencia y correo de contacto del desarrollador.
   - En **Ámbitos (Scopes)**, añade el ámbito restringido:
     - `https://www.googleapis.com/auth/drive.appdata`
   - Añade tu correo como usuario de prueba si la app está en modo de prueba.

4. **Crear Credenciales OAuth (Cliente Android / Web)**:
   - Ve a **APIs y servicios > Credenciales > Crear credenciales > ID de cliente de OAuth**.
   - **Para Móvil (Android)**: Selecciona tipo *Android*, introduce el nombre del paquete `com.tivipro` y la huella digital SHA-1 de tu certificado de firma de depuración/liberación.
   - **Para Web / Dispositivo (Cliente OAuth Web)**: Crea también un cliente de tipo *Aplicación web* para obtener el `Client ID` y `Client Secret` necesarios para la autenticación por token y actualización en segundo plano.

5. **Configurar en `local.properties`**:
   Añade las credenciales en tu archivo `local.properties` (que está excluido de Git):
   ```properties
   GOOGLE_DRIVE_CLIENT_ID="tu_client_id_de_google.apps.googleusercontent.com"
   GOOGLE_DRIVE_CLIENT_SECRET="tu_client_secret_de_google"
   ```
