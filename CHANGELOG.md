# Historial de cambios

Los cambios de cada entrega se consolidan al preparar una línea base en `main`, según la [guía de contribución](https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/CONTRIBUTING.md). Los tags se crean sobre los commits de entrega aprobados.

## 0.3.0 — 2026-12-05

Línea base previa al Hito 6. La fecha identifica la preparación del corte.
La revisión de referencia de los contratos y diagramas es [G2-Despacho-Specs `main` en `b6db9c0`](https://github.com/Taller-SW-Web/G2-Despacho-Specs/tree/b6db9c043d5218b45dd6bf027f5d7ad901f578eb).

### Añadido

- F-01: administración de distritos, importación y validación de geometrías, mapas administrativos y selección geográfica para zonas.
- F-02: adelanto auditado e idempotente de un despacho pendiente a la fecha operativa actual.
- F-03/F-06: recuperación de jornadas anteriores mediante el corte automático configurable y visualización de jornadas anteriores activas en el monitoreo.
- Ventas: reenvío manual de eventos que quedaron en `ENVIO_FALLIDO`.
- CI/CD: análisis de código con CodeQL, revisión de dependencias y secretos, escaneo de imágenes con Trivy y verificación del commit desplegado con Actuator.

### Cambiado

- La mensajería interna incorpora RabbitMQ para actualizar proyecciones y liberar reservas. El transporte predeterminado sigue siendo HTTP mientras `RABBITMQ_HABILITADO` esté desactivado.
- Gestión incorpora un respaldo temporal configurable para datos físicos de Productos. Las cotizaciones que lo usan quedan marcadas como simuladas.

### Corregido

- La documentación interactiva de Gestión y Operación usa Scalar para retirar la versión de DOMPurify incluida en Swagger UI que reportó Dependency-Check. Springdoc conserva los contratos OpenAPI en JSON y YAML.
- La apertura de jornadas identifica las que bloquean la operación. La asignación conserva la precisión de la carga enviada a Operación.
- El historial de incidencias muestra la anulación con su motivo. La paginación de flota evita el desbordamiento al calcular el desplazamiento.

El soporte del nuevo prefijo y de la clave de suscripción de Seguridad mediante APIM queda para una entrega posterior.

## 0.2.0 — 2026-11-09

La fecha identifica la preparación del corte.

### Añadido

- F-02: consulta y reordenamiento de rutas, reasignación con motivo y transferencia de reservas, y cancelación por anulación del pedido con recuperación de solicitudes.
- F-03: comandos idempotentes de inicio de traslado, entrega y fallo con evidencia en Operación. Gestión coordina las transiciones, el historial, la proyección, la liberación de capacidad y los eventos a Ventas. Las consultas del repartidor incluyen hitos y el resumen de jornada.
- F-04: confirmación de recepción en centro con liberación recuperable de capacidad, reprogramación y cierre administrativo como `DEVUELTO_A_ORIGEN`. Gestión conserva el resultado de los comandos y registra su historial.
- F-01: consulta de los datos físicos de Productos (G6), persistencia de cotizaciones exactas con su instantánea de tarifa y redondeos acordados. El catálogo simulado se activa mediante un perfil de prueba.
- RT-04: consulta de seguimiento por pedido para los canales autorizados.
- Gateway: rutas de acceso humano, MFA, renovación y cierre de sesión. Seguridad temporal incorpora cuentas ficticias para probar los dos perfiles.
- CI/CD: pruebas y construcción de imágenes, publicación en GHCR desde `main`, compuerta de despliegue en Render y comprobación posterior de salud.
- Diagnóstico opcional de salud de Seguridad (G7) y Productos (G6) para las pruebas de cotización.

### Cambiado

- Gestión y Operación autentican a `modulo-despacho` en rutas internas sin scopes internos. Los permisos de las rutas externas se mantienen.
- El cierre de jornada del repartidor resuelve los pendientes como `FALLIDO` con motivo `NO_INTENTADO` antes de cerrar y conserva la clave de idempotencia.
- El entorno local usa un Compose con Gateway, Gestión, Operación, Seguridad temporal y PostgreSQL/PostGIS. Las bases separadas aplican sus propias migraciones.
- F-05/F-06: validación JWT alineada con el contrato de Seguridad y auditoría de cierres de jornada por baja de repartidor o retiro de vehículo.

### Corregido

- Compatibilidad con las respuestas de firma de carga y lectura de evidencias, y encabezados CORS duplicados en el acceso.
- Conteo de despachos no intentados en el resumen del repartidor y correspondencia de distrito y código postal en simulaciones.

## 0.1.0

Primera línea base de código documentada, correspondiente al commit del 17/10/2026 identificado por el tag [v0.1.0](https://github.com/Taller-SW-Web/G2-Despacho-Backend/tree/v0.1.0).

### Añadido

- Base del API Gateway y de los servicios Gestión de Despachos y Operación de Reparto, con Dockerfiles y configuración de despliegue.
- Implementaciones iniciales de zonas y cotización, programación y asignación, consultas de entregas fallidas y detalle, flota, jornadas y evidencias.
- Validación JWT, permisos y emisor temporal para pruebas locales.
- Pruebas unitarias, HTTP y de persistencia con PostgreSQL para los comportamientos implementados.
