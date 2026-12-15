# Distribución de Café Smart

[Descargar Café Smart](https://cafe-smart-android.vercel.app/CafeSmart.apk) · [Instalación](https://cafe-smart-android.vercel.app/#instalar) · [Versiones](https://github.com/CAFE-SMART/cafe-smart/releases)

## Arquitectura

El módulo Android `app` usa Kotlin, Compose Material 3, Navigation, ViewModels, repositorios y Room con KSP. Guarda datos locales. Firebase aporta Authentication y Analytics. El acceso con Google usa Credential Manager. Vercel aloja exclusivamente el sitio estático de distribución en `site/`. La aplicación sigue siendo nativa.

El diseño toma como referencia [Landing page · Escritorio (1440) · v2](https://www.figma.com/design/ctpnGACTdN2Oyubg76KG5r/?node-id=4237-80). Incluye recursos locales de Figma e Inter del proyecto. Las pantallas son ilustraciones del prototipo. El asistente se identifica como concepto. El selector de planes permite comparar los perfiles. El registro se realiza en Android. El CSS base de utilidades ya está compilado con Tailwind 3.4.17. Los ajustes de adaptación están en `site/site.css`.

## Compilar y probar

Usar JDK 21, el wrapper Gradle 9.5.0, AGP 9.3.3, Kotlin 2.4.21, Android SDK 37 y Build Tools 37.0.0. El código apunta a Java 11. La app admite desde API 24 y apunta a API 37. Configurar ANDROID_HOME o sdk.dir en local.properties.

Descargar la configuración Android de Firebase para `com.cafesmart.app` en `app/google-services.json`. Debe incluir el cliente web OAuth de tipo 3 del proyecto. La plantilla de CI no sirve para distribución. El plugin genera default_web_client_id. Registrar la huella del certificado de distribución en Firebase y validar el acceso con Google en un dispositivo antes de anunciarlo como verificado. [Guía de Firebase](https://firebase.google.com/docs/auth/android/google-signin).

```sh
bash gradlew test assembleRelease
```

En Windows ejecutar `./gradlew.bat test assembleRelease`. Los resultados quedan en `app/build/reports/tests/testDebugUnitTest/`. La salida `app/build/outputs/apk/release/app-release-unsigned.apk` requiere firma. La variante release desactiva DATOS_DEMO.

## Firma y publicación

La primera versión 1.0 (código 1) procede de `57a8e0891ac1f8e246c40701cd08f012ad5d1cb5`. Se firmó con apksigner y se publicó en [v1.0](https://github.com/CAFE-SMART/cafe-smart/releases/tag/v1.0).

- SHA-256 del certificado de distribución: `a0d15c88eb63752976b00f58e0a9151e5f8927a4fa5fdab0e2d44e48b4ec20f2`.
- SHA-1 para Firebase: `3B:43:95:35:91:91:05:E3:DC:E6:7C:71:69:96:39:09:28:74:98:78`.
- SHA-256 del APK 1.0: `06ee0a0fbb9125624a9ff00925e25244eeecfbbcdae5bb40aeae458ed723bdb2`.

El entorno de GitHub Actions `android-release` admite solo la rama main. Sus secretos son GOOGLE_SERVICES_B64 (JSON Android), ANDROID_KEYSTORE_B64 (PKCS12) y ANDROID_STORE_PASSWORD. El formato Base64 es transporte. Mantener siempre los valores en el almacén de secretos y una copia cifrada de recuperación bajo custodia del equipo. Conservar la misma clave para actualizar instalaciones previas. No borrar los datos de una instalación con firma incompatible.

## Publicación automática

No hay que tocar la versión a mano. Cada vez que un PR aprobado llega a main, el workflow `Distribuir Café Smart` hace esto:

1. **Plan** (`scripts/distribucion/planificar.sh`). Lee la última release y su `version.json`, y compara su commit con el de main. Solo publica si cambió algo que forma parte del APK.
2. **Versión**. Sube el último número: 1.0 → 1.0.1 → 1.0.2… `versionCode` suma 1 a la última release. Los valores llegan a Gradle con `-PcafeSmartVersionCode` y `-PcafeSmartVersionName`, sin commits en main. Sin esas propiedades, una compilación local queda en 1 / "1.0".
3. **Pruebas y APK**. Ejecuta `test assembleRelease` y comprueba que el APK tenga la versión calculada y el id `com.cafesmart.app`.
4. **Firma**. Firma con la llave del entorno `android-release` y exige el certificado `a0d15c88…20f2`. Así los celulares con la app instalada pueden actualizar.
5. **Release**. Antes de publicar comprueba que la última release no haya cambiado y que la etiqueta nueva no exista. Luego crea la release con `CafeSmart.apk`, `CafeSmart.apk.sha256` (fin LF) y `version.json`.
6. **Comprobación pública**. Descarga el APK desde Vercel hasta que coincida con la suma de la release nueva.

Si fallan las pruebas, la compilación o la firma, no se publica nada y la versión anterior sigue disponible.

**Publican** los cambios en `app/` (Kotlin, Compose, ViewModels, repositorios, navegación, recursos, `AndroidManifest.xml`, `build.gradle.kts`, reglas de ProGuard), `gradle/` (dependencias y wrapper), `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` y `gradlew`.

**No publican** los cambios en `app/src/test`, `app/src/androidTest`, archivos `.md`, `docs/` (capturas incluidas), `site/`, `.github/` ni `app/google-services.json.example`.

Para elegir otra versión:

- Poner `[version:menor]` (1.0.3 → 1.1) o `[version:mayor]` (1.4 → 2.0) en el título del PR o en el mensaje del commit que llega a main.
- Poner `[sin-apk]` para integrar un cambio sin publicar. El siguiente cambio de la app sí publicará, e incluirá también ese.
- Ejecutar el workflow a mano desde main (Actions → Distribuir Café Smart → Run workflow) con `parche`, `menor` o `mayor`. `parche` solo publica si hay cambios sin publicar; `menor` y `mayor` publican siempre.

Las ejecuciones se encolan de una en una (`concurrency`), así que dos integraciones seguidas generan versiones consecutivas sin chocar. Repetir una ejecución sobre el mismo código no crea otra release. Nunca se sobrescriben etiquetas: para revertir algo, se publica la corrección con un código superior.

## Vercel y comprobación

El proyecto `cafe-smart-android` sirve `site/` sin compilación. El enlace /CafeSmart.apk redirige a GitHub Releases/latest/download. El sitio consulta la versión pública en la API de GitHub. Si la consulta falla, el enlace de descarga se mantiene y el usuario puede abrir Versiones. Actions compara el APK obtenido desde Vercel con la suma de la publicación. Fuera de main, el workflow solo calcula el plan (sin secretos) y hace la comprobación pública: nunca firma ni publica. Una release nueva no requiere desplegar Vercel; el enlace cambia solo.

La entrega de nuevos APK no requiere token de Vercel. Para cambiar HTML, CSS o recursos, desplegar de nuevo solo `site/` mediante la API de Vercel o desde una sesión autenticada de la CLI con el proyecto correcto.

```sh
cd site
vercel link --project cafe-smart-android --scope airsense-projects
vercel deploy --prod --scope airsense-projects
```

Comprobar el sitio sin sesión en móvil y escritorio, la navegación, el selector y la descarga. Para validar el APK en un directorio temporal con Android Build Tools en PATH:

```sh
curl -fL https://cafe-smart-android.vercel.app/CafeSmart.apk -o CafeSmart.apk
curl -fL https://github.com/CAFE-SMART/cafe-smart/releases/latest/download/CafeSmart.apk.sha256 -o checksum
tr -d '\r' < checksum | sha256sum -c -
apksigner verify --verbose --print-certs CafeSmart.apk
```

El archivo de suma de la v1.0 tiene fin de línea CRLF. Por eso se quita `\r` antes de `sha256sum -c`: así funciona igual en Linux y en Git Bash. Las versiones nuevas se publican con fin LF. En Windows con PowerShell:

```powershell
$esperado = ((Get-Content checksum -Raw).Trim() -split '\s+')[0]
(Get-FileHash CafeSmart.apk -Algorithm SHA256).Hash.ToLower() -eq $esperado
```

Debe responder `True`.
