# Convenciones de Economize

- Kotlin y Gradle Kotlin DSL. Mantener las versiones en gradle/libs.versions.toml.
- Nombres de código en inglés y textos de interfaz traducibles, inicialmente en español.
- Compose observa StateFlow con ciclo de vida. Las escrituras pasan por el ViewModel y los repositorios.
- Almacenar dinero en Long, usar aritmética comprobada y BigDecimal para porcentajes. Un costo ausente es null.
- Conservar históricos e idempotencia. Cambiar contratos persistidos requiere migración y revisión del formato de respaldo.
- Trabajar en almacenamiento privado. Usar Photo Picker y Storage Access Framework para intercambios explícitos.
- Ejecutar assembleDebug y testDebugUnitTest tras los cambios. Usar connectedDebugAndroidTest sobre un dispositivo de pruebas. Documentar fallos observados en PLAN.md.
