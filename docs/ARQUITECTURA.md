# Arquitectura y persistencia

Economize contiene un módulo Android con entrada Hilt y pantallas Compose agrupadas en feature. MainActivity es propietaria del BusinessViewModel compartido por los destinos. Navigation Compose conserva las pilas y el estado guardable. El carrito tiene persistencia independiente en Room.

Las pantallas observan LoadState y el progreso mediante collectAsStateWithLifecycle. Las acciones se envían al ViewModel y se ejecutan mediante BusinessRepository. El repositorio local serializa las escrituras, usa transacciones de Room para los cambios relacionados y observa la invalidación de tablas. Las lecturas de disco y la preparación de imágenes se ejecutan fuera del hilo principal. Las consultas de detalle de las partidas se realizan al abrir una venta. Los formularios mantienen el borrador local hasta que se confirma la escritura.

## Modelo relacional

```mermaid
erDiagram
    CATEGORIES o|--o{ PRODUCTS : agrupa
    PRODUCTS ||--o| CART : contiene
    SALES ||--|{ ITEMS : documenta
    PRODUCTS o|--o{ ITEMS : referencia
    CATEGORIES {
        string id PK
    }
    PRODUCTS {
        string id PK
        string categoryId FK
        long price
        long cost
    }
    CART {
        string productId PK,FK
        int quantity
    }
    SALES {
        string id PK
        long date
        long total
        long cost
        string status
    }
    ITEMS {
        string id PK
        string saleId FK
        string productId FK
        string name
        long price
        long cost
        long subtotal
    }
    MOVEMENTS {
        string id PK
        string type
        string category
        long date
        long amount
    }
    PENDING_PROFILE {
        int slot PK
        string json
    }
```

Las claves de registros son UUID o identificadores estables de plantilla. Las categorías tienen nombre único. Las referencias de categoría y de producto histórico admiten SET NULL. Las partidas contienen una instantánea de cada producto. Las fechas y claves externas tienen índices. El esquema exportado de Room está en app/schemas. La migración 1→2 añade el registro de recuperación de preferencias y conserva los datos del catálogo y del libro de ventas.

## Consistencia de operaciones

**Cobro.** La operación relee el carrito en la transacción y compara todas las partidas con el resumen confirmado. Inserta una venta con identificador único, escribe sus partidas y vacía el carrito. Un fallo revierte las tres operaciones. Un segundo intento sobre el carrito vacío o un identificador ya usado se rechaza.

**Identidad.** DataStore guarda un perfil versionado en almacenamiento privado. El Photo Picker proporciona una imagen que se reduce a un máximo de 512 píxeles por lado. La copia PNG se guarda en el perfil para que los permisos temporales de la URI puedan caducar. Una plantilla solo añade productos de identificadores ausentes.

**Restauración.** El formato JSON v1 comprueba nombres, identificadores, duplicados, claves externas, tipos, cantidades, costos, totales y consistencia entre partidas y ventas. El lector admite archivos de hasta 64 MiB. La selección requiere confirmación. Room sustituye las tablas y escribe el perfil pendiente en una transacción. El repositorio aplica el perfil en DataStore y retira el pendiente. Si se interrumpe entre estos pasos, la siguiente apertura completa la operación antes de entregar los datos a la interfaz. El archivo se lee por completo antes de sustituir el negocio.

## Ampliaciones

Para añadir un tipo de movimiento, actualiza MovementType, sus categorías, la validación del respaldo, las fórmulas y las pruebas. Decide cómo participa en caja, utilidad e inversión. Para agregar monedas con otra cantidad de decimales, amplía el contrato de unidades menores y versiona el respaldo. Para cambiar entidades, incrementa la versión de Room, conserva los esquemas exportados y verifica una migración desde la versión anterior. Para una traducción, crea un directorio values de la configuración regional con las mismas claves de strings.xml e interface.xml.
