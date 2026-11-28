# Mantenimiento de Economize

## Publicar una nueva versión

El flujo incluye `update.json` como archivo de la release estable junto al APK. Genera `versionCode` y `versionName` a partir del APK compilado. La app compara el código numérico con el instalado y abre la descarga de esa versión concreta. Mantén el nombre de archivo `Economize.apk` y las etiquetas con el formato `v1.2` o `v1.2.1`.

1. Configura una vez los secretos de GitHub Actions del repositorio indicados abajo. Conserva una copia segura del mismo almacén de firma para futuras actualizaciones.
2. Incrementa `versionCode` y actualiza `versionName` en [la configuración Android](../app/build.gradle.kts). Ejecuta las pruebas y sube ese commit al repositorio.
3. Crea y sube una etiqueta con el prefijo `v` y el valor exacto de `versionName`. Por ejemplo, si la versión es `1.1`, usa `git tag -a v1.1 -m "Economize 1.1"` y después `git push origin v1.1`.
4. El [flujo de publicación](../.github/workflows/release.yml) compila la variante release, ejecuta las pruebas unitarias y Lint, comprueba la etiqueta, firma el APK y publica los archivos en GitHub Releases. Cada actualización se instala desde su APK.

| Secreto de Actions | Contenido |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Almacén de firma de distribución codificado en Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Contraseña del almacén |
| `ANDROID_KEY_ALIAS` | Alias de la clave de distribución |
| `ANDROID_KEY_PASSWORD` | Contraseña de la clave |

Puedes crear el almacén con **Build → Generate Signed Bundle / APK** en Android Studio. Guarda el archivo fuera del proyecto y añade los secretos desde **Settings → Secrets and variables → Actions**. Para firmar todas las actualizaciones, conserva el archivo y sus contraseñas.

## Compilar y ejecutar

Abre esta carpeta en Android Studio con soporte para Android Gradle Plugin 8.13.1. Usa JDK 17, Android SDK Platform 36 y Build Tools 35.0.0. El wrapper fija Gradle 8.13. La primera sincronización descarga las dependencias de Google Maven y Maven Central.

Desde PowerShell en esta carpeta:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
.\gradlew.bat lintDebug
```

La instrumentación requiere un emulador o dispositivo de pruebas iniciado y visible en `adb devices`. En macOS y Linux usa `./gradlew`. El SDK puede indicarse con ANDROID_HOME o con sdk.dir en local.properties.

Instala el APK de depuración con Android Studio o con:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.economize.pos/.MainActivity
```

Android 8.0 o superior puede ejecutar el APK. Para actualizar conservando el negocio, usa el mismo identificador y certificado de firma. La desinstalación elimina el almacenamiento privado. Antes de trasladar la app a otro dispositivo o cambiar de firma, exporta un respaldo y consérvalo fuera del dispositivo.
