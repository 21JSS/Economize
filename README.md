# Economize para Android

Punto de venta y control de efectivo para un negocio en un dispositivo. La configuración inicial crea la identidad del negocio. La plantilla en blanco inicia con el catálogo vacío. Las otras plantillas añaden dos productos de ejemplo con precios editables y costos pendientes. La primera venta requiere una confirmación de cobro en Vender.

## Descargar y actualizar

Las versiones de distribución se publican en [GitHub Releases de Economize](https://github.com/21JSS/Economize/releases). Cada publicación contiene las notas de la versión, el instalador `Economize.apk` y su suma SHA-256. La primera descarga aparecerá cuando el mantenedor publique la primera etiqueta de versión con la firma configurada.

Desde Android 8 o superior, abre Releases en el navegador, descarga el APK de la versión deseada y ábrelo para instalar. Para actualizar, instala la nueva versión sobre la anterior. Android comprueba el identificador y la firma y mantiene el almacenamiento privado del negocio. Antes de pasar de una instalación de depuración a la distribución firmada, exporta un respaldo JSON para poder trasladar el negocio entre firmas.

## Publicar una nueva versión

1. Configura una vez los secretos de GitHub Actions del repositorio indicados abajo. Conserva una copia segura del mismo almacén de firma para futuras actualizaciones.
2. Incrementa `versionCode` y actualiza `versionName` en [la configuración Android](app/build.gradle.kts). Ejecuta las pruebas y sube ese commit al repositorio.
3. Crea y sube una etiqueta con el prefijo `v` y el valor exacto de `versionName`. Por ejemplo, si la versión es `1.1`, usa `git tag -a v1.1 -m "Economize 1.1"` y después `git push origin v1.1`.
4. El [flujo de publicación](.github/workflows/release.yml) compila la variante release, ejecuta las pruebas unitarias y Lint, comprueba la etiqueta, firma el APK y publica los archivos en GitHub Releases. Cada actualización se instala desde su APK.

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

## Operación

- **Inicio** reúne caja, ingresos, egresos, utilidad, seis días de actividad y movimientos recientes. Selecciona una barra para leer los importes del día.
- **Vender** muestra los productos activos. Toca un producto para sumarlo. Abre el carrito desde el total inferior o pulsa Cobrar venta para revisar las partidas y confirmar. Tras guardar la venta, la app muestra el aviso y emite un tono breve con el volumen de notificaciones. Respeta los modos silencio y vibración.
- **Menú** permite administrar productos y categorías. Al pausar o eliminar un producto se retira del carrito. Las partidas vendidas conservan el nombre, el precio y el costo originales.
- **Balance** permite registrar y editar movimientos, consultar periodos y anular ventas desde el detalle. Una anulación permanece en el historial.
- **Personalizar** permite cambiar identidad, apariencia, plantilla y preferencias. El cambio de moneda está disponible antes de registrar importes. Los precios de las plantillas se expresan en la moneda elegida. Revisa sus precios y costos antes de vender.
- **Respaldo local** usa el selector de documentos de Android. El JSON incluye preferencias, logotipo, catálogo, carrito, ventas con partidas y movimientos. El CSV ofrece una fila por venta o movimiento con importe de valor absoluto, tipo, estado y moneda. Una venta anulada sigue identificada como tal en la exportación.

El respaldo JSON contiene información comercial legible. El destino lo elige quien opera el dispositivo. La aplicación carece de permiso de Internet, registro de usuarios y analítica. El cobro registra el pago recibido por el negocio.

## Mantenimiento

- [Arquitectura, modelo de datos y ampliaciones](docs/ARQUITECTURA.md)
- [Fórmulas y reglas de clasificación](docs/FINANZAS.md)
- [Plan, auditoría y resultado de pruebas](PLAN.md)
- [Convenciones del proyecto](AGENTS.md)
