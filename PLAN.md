# Economize · Plan de entrega

Proyecto Android nuevo. JDK 17, SDK 36 y Gradle 8.13 disponibles. Mínimo API 26. La caché local carece de Room y Hilt, así que la primera compilación requiere acceso a Maven. El funcionamiento instalado es local.

| Fase | Trabajo | Criterio de aceptación |
|---|---|---|
| 1 | Gradle, catálogo de versiones, wrapper y manifiesto | Ensamblar debug con JDK 17 |
| 2 | Entidades, índices, DAO, repositorios, migración, preferencias y DI | Integridad referencial y escrituras atómicas |
| 3 | Dinero exacto, fechas locales, carrito e indicadores | JUnit cubre límites, costos desconocidos y anulaciones |
| 4 | Esquema tonal Material, componentes y navegación | Cuatro destinos conservan su estado |
| 5 | Identidad, plantillas, tema y logotipo privado | Alta inicial sin finanzas ficticias |
| 6 | Menú y categorías | Crear, filtrar, editar, pausar y eliminar |
| 7 | Venta local y carrito recuperable | Confirmar una vez y conservar los precios históricos |
| 8 | Inicio, periodos, gráfico y movimientos | Conciliar caja y consultar detalle y anulaciones |
| 9 | SAF, JSON versionado y CSV | Validar antes de sustituir datos y recuperar tras interrupción |
| 10 | Pruebas locales, instrumentación, revisión visual y APK | Registrar resultados observados y pendientes |

## Diseño acordado

Un módulo Android con paquetes por responsabilidad. Compose emite acciones al ViewModel. Los repositorios coordinan Room y DataStore. El dominio calcula en unidades menores y conoce los límites de los periodos. Categoría → productos, venta → partidas, producto → partidas históricas por referencia opcional. Los movimientos manuales son independientes. Una venta anulada conserva sus partidas.

Se distinguirán los insumos y activos de los gastos de operación. Los egresos sin clasificación operativa reducen la caja. Un costo desconocido impide calcular utilidad. Los cambios de plantilla son aditivos. Un respaldo que reemplace datos requiere confirmación y validación previa.

## Registro de verificación

| Entrega | Evidencia hasta la integración |
|---|---|
| Preparación | Repositorio nuevo, wrapper generado con Gradle 8.13, build inicial correcto. SDK 36 es compatible con el plugin Android elegido. |
| Persistencia y dominio | Room exportó el esquema v2. Pasaron los nueve casos JUnit de dinero, periodos, carrito, clasificación, validación y reportes. |
| Diseño e identidad | Temas tonales de ocho semillas y HEX, copia privada del logotipo y plantillas aditivas. Se verificó el cambio de nombre y tema en Compose y la recuperación del logotipo desde un respaldo. |
| Catálogo y ventas | El recorrido instrumentado creó un producto, navegó con el carrito y confirmó el cobro. Las pruebas comprobaron el precio histórico, la anulación, la prevención de duplicados y el rollback de una inserción fallida. |
| Finanzas | La prueba de interfaz registró un ingreso y un gasto y comprobó el balance resultante. Las pruebas unitarias cubren costos desconocidos, pérdidas y denominadores cero. |
| Respaldo | Se verificaron exportación y lectura JSON, restauración, CSV, rechazo de referencias inválidas y recuperación de una escritura pendiente de DataStore. |
| Auditoría intermedia | APK firmado de depuración. En Android 15 (AVD Pixel 9), 11 pruebas instrumentadas superadas junto con las 9 pruebas locales. |

### Incidencias resueltas

Durante la integración se corrigieron conflictos de importación de recursos y fechas, una importación innecesaria de Espresso, el contraste de la barra de estado y el acceso a una API de color restringida. El tema usa ahora la biblioteca pública de utilidades HCT de MaterialKolor. Las primeras pruebas de interfaz detectaron que los avisos podían cubrir los controles inferiores. Se reservó espacio independiente para el aviso, se ajustó el retorno a Inicio y se verificó la selección del tema después de desplazar el formulario.

Las tareas de compilación y regresión se agruparon por hitos de integración. La verificación del APK final comprende el arranque de MainActivity con Hilt, los cambios de lectura y escritura del respaldo y el selector segmentado de periodos.

### Ampliación solicitada durante la verificación

El cobro correcto activa un tono breve mediante el canal de notificaciones de Android y muestra el aviso visual. El modo silencio, la vibración y el volumen de notificaciones en cero inhiben el tono. La señal se emite tras confirmar la escritura, no requiere permisos ni altera el formato de los datos. La prueba del POS cuenta la señal después del cobro; una prueba local cubre los cuatro casos de volumen y modo.

Tras recuperar el emulador en la sesión final, Android rechazó una primera instalación porque su proveedor de ajustes todavía estaba arrancando. Se esperó a la propiedad de arranque completo y se confirmó modo avión activo y Wi-Fi deshabilitado antes de repetir las pruebas.

## Resultado final del APK de depuración

| Comprobación | Resultado observado |
|---|---|
| Ensamblado e identidad | Gradle completó assembleDebug. El APK de 16 008 096 bytes usa el paquete com.economize.pos, API mínima 26 y objetivo 36. apksigner verificó la firma de depuración v2. |
| Dominio y política de audio | 10 pruebas JUnit aprobadas, sin fallos ni errores. |
| Android 15 sin conexión | 13 pruebas instrumentadas aprobadas, sin fallos ni omisiones, en Pixel 9 virtual con modo avión y Wi-Fi apagado. Incluyen arranque de MainActivity, recreación, identidad, navegación, ventas, movimientos, almacenamiento y respaldo. |
| Sonido definitivo | WAV mono de 120 ms, tono de 1200 Hz con envolvente suave y pico de −28 dBFS. La prueba del archivo empaquetado comprobó que la energía por debajo de 250 Hz es inferior a una millonésima de la energía del tono principal y que Android completa la reproducción. Coinciden los SHA-256 del sonido entregado y el incluido en el APK. |
| Revisión visual | Se inspeccionaron la configuración inicial y el POS en el Pixel 9. Se comprobó el arranque en frío desde el APK instalado. |
| Lint | lintDebug correcto, cero errores y 20 avisos sobre versiones de herramientas, dependencias y SDK objetivo. |
| Permisos | El APK declara el permiso privado de receptor de AndroidX. No solicita acceso a Internet ni almacenamiento compartido. |

SHA-256 del APK verificado: `ae726259ee4b46b812b7b23b8e9a30e1a447300e0330d768e9bea714447cf056`.

La verificación física del nivel sonoro en altavoces, TalkBack en hardware, la ejecución en API 26 y mediciones de rendimiento en dispositivos de gama baja quedan fuera de la evidencia obtenida. El perfil de prueba cubre Android 15 emulado. Los selectores de documentos y fotos dependen del proveedor que Android tenga instalado; las pruebas automatizadas comprueban el procesamiento de los archivos, la recuperación y los flujos de negocio.

## Distribución en GitHub

La variante release compiló con assembleRelease. Pasaron testReleaseUnitTest y lintRelease, y zipalign verificó la alineación del APK de distribución antes de firmarlo. El flujo de GitHub Actions se activa al subir una etiqueta de versión, verifica su coincidencia con el APK y usa los secretos de firma del mantenedor. La publicación remota del primer instalador se ejecutará al crear esa primera versión.

## Actualizaciones desde GitHub · versión 1.1

El aviso compara el código de versión publicado con el instalado. Las preferencias de actualización se guardan aparte del negocio. Se conserva el esquema de Room y el formato de respaldo de la versión 1.0.

En Windows, la primera ejecución de Gradle terminó durante la configuración porque el daemon no encontró la cadena de herramientas Java 17. Se indicó la instalación local al wrapper con `"-Porg.gradle.java.installations.paths=$env:JAVA_HOME"`.

Se generó el APK debug 1.1 (código 2). Pasaron las 10 pruebas unitarias y las 15 instrumentadas en el Pixel 9 con Android 15. Se comprobó que una versión igual queda oculta, una superior se anuncia y el aplazamiento se conserva al volver a consultar. Lint finalizó sin errores.
