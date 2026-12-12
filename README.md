# G2 — Backend de Despacho y Entrega a Domicilio

Gateway, Gestión de Despachos y Operación de Reparto y Flota son aplicaciones Spring Boot independientes. Las aplicaciones web y los módulos externos consumen las APIs públicas a través del Gateway. Gestión y Operación tienen bases propias.

## Arranque local

Con Docker Desktop iniciado y contenedores Linux en una máquina compatible con la imagen PostGIS `amd64`, ejecutar desde la raíz:

```powershell
docker compose up -d --build
docker compose ps
```

Compose compila con Java 21 dentro de las imágenes y arranca seis contenedores, incluido RabbitMQ. La primera construcción descarga imágenes y dependencias. Se puede añadir `--wait` al comando de arranque para esperar a que pasen las comprobaciones de salud.

| Servicio | Dirección predeterminada |
|---|---|
| API Gateway | `http://localhost:8080` |
| Gestión de Despachos | `http://localhost:8081/scalar` |
| Operación de Reparto y Flota | `http://localhost:8082/scalar` |
| Seguridad temporal | `http://127.0.0.1:8090` |
| PostgreSQL/PostGIS | `localhost:15432` |
| RabbitMQ (AMQP / gestión) | `localhost:5672` / `http://localhost:15672` |

La documentación interactiva usa Scalar. Springdoc sigue publicando OpenAPI en `/v3/api-docs` (JSON) y `/v3/api-docs.yaml` (YAML) cuando la documentación está habilitada.

### Documentación por consumidor

Scalar ofrece un selector de documentos por servicio:

| Servicio | Documento | URL relativa |
|---|---|---|
| Gestión | Administración: F-01, F-02, F-04 y transversales | `/v3/api-docs/administracion` |
| Gestión | Integraciones con canales y Ventas | `/v3/api-docs/integraciones` |
| Operación | Administración: F-05, F-06 y lectura de evidencias | `/v3/api-docs/administracion` |
| Operación | Repartidor: F-03, contexto F-06 y evidencias | `/v3/api-docs/repartidor` |

El documento general y los grupos públicos excluyen las operaciones `/internal/v1/**`. Las operaciones públicas conservan como servidor `GATEWAY_PUBLIC_URL`; las rutas, seguridad y CORS del Gateway no forman parte de este cambio. En local ya se admiten los orígenes predeterminados `http://localhost:8081` y `http://localhost:8082`. Para otro origen, comprobar la ejecución desde navegador con la configuración vigente y registrar cualquier limitación.

La documentación interna se habilita exclusivamente para una instancia local o de red restringida añadiendo el perfil `documentacion-interna`, junto con `DOCUMENTACION_HABILITADA=true`. Ese perfil añade `/v3/api-docs/interna` al selector. `DOCUMENTACION_URL_INTERNA` define el servidor de esas operaciones: por defecto `http://localhost:8081` en Gestión y `http://localhost:8082` en Operación. Las páginas y documentos de documentación habilitados tienen acceso GET sin autenticación; el perfil interno debe permanecer desactivado en instancias públicas. La ejecución de las operaciones sigue requiriendo sus credenciales de negocio.

Las pruebas `DocumentacionOpenApiTests` generan JSON reproducibles en `target/openapi/` de cada servicio usando controladores reales y PostgreSQL/PostGIS desechables. Comprueban clasificación, servidores, referencias de esquema, separación pública/interna, documentación deshabilitada y catálogo físico local. El perfil `integracion-local` representa una API reducida y no debe utilizarse para acreditar el catálogo real. Los contratos canónicos y las diferencias abiertas se registran en [Specs](https://github.com/Taller-SW-Web/G2-Despacho-Specs/tree/main/integraciones).

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
docker compose logs --tail=100 api-gateway servicio-gestion-despachos servicio-operacion-reparto
```

`docker compose stop` detiene los contenedores. `docker compose down` elimina contenedores y red y conserva el volumen. Añadir `-v` elimina también los datos locales de este proyecto.

## Variables locales

Compose usa los valores de [compose.yaml](./compose.yaml) y lee automáticamente el `.env` de la raíz si existe. Usar [.env.example](./.env.example) como plantilla para cambiar puertos o configurar integraciones. Las variables de la terminal pueden prevalecer. Para un arranque con la plantilla explícita se puede ejecutar `docker compose --env-file .env.example up -d --build`.

Las aplicaciones del frontend se ejecutan aparte y tienen sus propios archivos `.env`. Con los puertos predeterminados, ambas apuntan al Gateway en 8080. Ver el [arranque de las dos interfaces](https://github.com/Taller-SW-Web/G2-Despacho-Frontend#arranque-local).

## Bases y migraciones

En el primer arranque con un volumen vacío, [init-db.sql](./init-db.sql) crea `despacho_gestion` y `despacho_operacion` en el PostgreSQL local. Flyway aplica **V1–V13 en Gestión** y **V1–V8 en Operación** en esta rama. Una base nueva incluye catálogos y esquema; las zonas, tarifas, perfiles, vehículos y despachos de prueba se preparan según el recorrido.

Para comprobar las migraciones con el usuario local predeterminado:

```powershell
docker compose exec postgres psql -U despacho_local -d despacho_gestion -c "SELECT version, description, success FROM public.flyway_schema_history ORDER BY installed_rank;"
docker compose exec postgres psql -U despacho_local -d despacho_operacion -c "SELECT version, description, success FROM public.flyway_schema_history ORDER BY installed_rank;"
```

El volumen local se reutiliza entre arranques. Para bases persistentes y ajustes de Flyway, consultar la [guía de despliegue](./docs/despliegue.md#configuración-de-los-servicios).

## Seguridad temporal y pruebas manuales

El Gateway enruta política, recuperación y cambio de contraseña hacia G7; el cambio exige JWT humano. El restablecimiento se realiza en la pantalla existente de G7 mediante su enlace de correo y no pasa por Gestión/Operación. Se reutilizan `SEGURIDAD_URL` y `SEGURIDAD_APIM_KEY`. El emisor temporal local no implementa estos flujos de contraseña.

El emisor local usa cuentas ficticias y firma JWT de prueba. El gestor `gestor@despacho.pe` accede con MFA y el buzón simulado de Vite. Los repartidores `gerardo@despacho.pe` y `kevin@despacho.pe` necesitan un perfil activo vinculado y una jornada. La clave local de las tres cuentas es `Ruta2026!`.

- **Recorrido operativo:** registrar zona, repartidor y vehículo, abrir una jornada y asignar un despacho simulado. El cierre de jornada registra los pendientes como `FALLIDO` con motivo `NO_INTENTADO`. En F-04 se puede confirmar su recepción y cerrarlo como `DEVUELTO_A_ORIGEN`. Para los pasos y datos, consultar la [guía de pruebas](./docs/pruebas.md#recorrido-local-desde-las-apps).
- **Cotización:** Seguridad local emite un token de servicio para Marketplace o Chatbot con `cotizaciones:calcular`. La cobertura se prueba con el Compose normal. Para calcular precio y plazo sin G6, activar el catálogo `productos-simulados` en Gestión y configurar una zona con tarifa. La [guía de Postman](./servicio-gestion-despachos/docs/pruebas-postman-local.md) incluye el override, el token y los cuerpos de ejemplo.
- **Seguimiento por pedido:** consultar el contrato [RT-04](https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/api-contract.md#6-rt-04-seguimiento-para-marketplace-y-chatbot) y el [cargador opcional de ejemplos](./pruebas/cargar_seguimientos_local.sql).
- **Eventos hacia Ventas:** Compose incluye `ventas-local`, un doble temporal que recibe el webhook de §7.3 en el puerto 8084, valida el token de servicio, descarta duplicados, evita retrocesos de estado y expone lo recibido en `/control`. Para el recorrido con la app del repartidor, consultar la [guía de pruebas](./docs/pruebas.md#eventos-hacia-ventas-con-ventas-local).
- **Mensajería interna:** el transporte RabbitMQ entre Gestión y Operación se activa con `RABBITMQ_HABILITADO=true` en el `.env` raíz y recreando los servicios. Con el valor por defecto `false`, los eventos internos siguen por las API REST internas. El detalle está en [cambios-rabbitmq-interno.md](./docs/cambios-rabbitmq-interno.md).
- **Dependencias externas:** Gestión usa Productos para cotizar con SKU y recibir pedidos reales, y entrega eventos a Ventas mediante el webhook configurado en `VENTAS_URL` (por omisión, `ventas-local`). Operación necesita un bucket privado para entregar o registrar fallos con foto. Consultar las [variables del entorno](./.env.example) y los [contratos de integración](https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/api-contract.md).
- Para activar la **contingencia de Productos**, configurar `PRODUCTOS_RESPALDO_TEMPORAL_HABILITADO=true` en el entorno de Gestión. Con Compose se configura en el `.env` raíz y se vuelve a levantar Gestión con `docker compose up -d --build servicio-gestion-despachos`. La cotización y la recepción de despachos usan `1 kg` y `20 × 15 × 10 cm` por unidad para cada SKU que Productos reporte en `noEncontrados` o para todo el lote ante un timeout, fallo de conexión o respuesta HTTP `5xx`. Gestión registra el uso del respaldo y marca las cotizaciones afectadas con `es_simulado=true`. El valor por defecto es `false`.

## Pruebas y contratos

La vinculación nueva de repartidores consulta la cuenta en Seguridad y exige `ACTIVO`.
Configurar `SEGURIDAD_USUARIOS_CLIENT_ID` (por defecto `modulo-despacho`) y
`SEGURIDAD_USUARIOS_CLIENT_SECRET` en Operación, con grant `usuarios:leer`.
Se reutilizan `SEGURIDAD_URL` y `SEGURIDAD_APIM_KEY`; no se reenvía el JWT del gestor.
Compose usa el secreto ficticio del emisor local, que solo reconoce sus cuentas sintéticas.
Sin credencial o con Seguridad no disponible, la nueva vinculación rechaza; repetir un
vínculo confirmado sigue siendo idempotente sin consultar G7. No hay cambios en jornadas/entregas.

Con Java 21, ejecutar `.\mvnw.cmd clean verify` en cada servicio afectado en Windows, o `./mvnw clean verify` en Linux. Las pruebas de integración requieren Docker y crean bases desechables con Testcontainers. El arranque de Compose construye las imágenes, mientras que Maven Wrapper ejecuta las suites.

El corte de F-03 se activa en Operación con `CORTE_JORNADA_HABILITADO=true`. La hora local en America/Bogota se configura con `CORTE_JORNADA_HORA` (por defecto `23:59`) y el intervalo con `CORTE_JORNADA_INTERVALO_MS` (por defecto `60000`). Las jornadas activas de fechas anteriores se revisan en el primer ciclo, incluso antes de la hora de hoy. Para una prueba manual, activar el corte en una base local con datos ficticios de ambos servicios y consultar las jornadas y Entregas fallidas después del ciclo.

La [guía de pruebas](./docs/pruebas.md) incluye los recorridos F-02 y F-04, el arranque de Gestión para Playwright y cómo distinguir resultados locales de la integración publicada. Para inspeccionar una base local, consultar la [guía de pgAdmin](./servicio-gestion-despachos/docs/conexion-pgadmin-local.md).

F-02 ofrece el detalle administrativo `GET /api/v1/despachos/{idDespacho}` para el gestor, sin exigir una incidencia. Las listas de ruta administrativa y propia presentan ordinales continuos; los espacios persistidos se conservan separados del ordinal visible. El cálculo de fecha programada usa lunes a viernes en Lima, sin feriados ni hora de corte. Los contratos y la evidencia permanecen en Specs.

La administración de distritos de F-01 dispone de un [recorrido aislado por Gateway y navegador](./docs/pruebas.md#administración-de-distritos-navegador-y-gateway-aislados), con base desechable, Seguridad temporal y Productos simulados.

## Geometrías y mapas administrativos de F-01

Distritos ofrece vista Tabla/Mapa e importación GeoJSON con previsualización, asociación por ubigeo, validación PostGIS y confirmación explícita. Zonas permite consultar su composición y seleccionar distritos desde el mapa del formulario. La cotización conserva su contrato y resolución por distrito/código postal.

V12 incorpora metadatos, propuestas temporales e histórico geográfico; no carga límites automáticamente. La [preparación reproducible](./datos/geometrias/README.md) fija origen, revisión, catálogo y huellas. El [recorrido de mapas](./docs/pruebas.md#geometrías-y-mapas-administrativos-f-01) usa exclusivamente PostGIS desechable, Gateway y Seguridad temporal.

`GEOMETRIAS_MAXIMO_BYTES=5242880` configura el cuerpo máximo de validación/importación en Gateway y Gestión. El máximo ordinario del Gateway continúa en `SOLICITUD_MAXIMO_BYTES=1048576`. Mantener ambos servicios con el mismo máximo geográfico y reiniciarlos al cambiarlo.

## Pipeline CI/CD

El [workflow](./.github/workflows/ci.yaml) ejecuta pruebas, la revisión de seguridad (dependencias, secretos, código con CodeQL, imágenes y SBOM) y construye imágenes. En `main`, la compuerta `CI backend verde` habilita el despliegue en Render y su verificación (salud, commit desplegado y seguridad activa) cuando los deploy hooks están configurados. La [guía de despliegue](./docs/despliegue.md) reúne variables, protección de ramas y diagnóstico.

El monitoreo del ambiente de demo usa Grafana Cloud: cada servicio expone `/actuator/prometheus` protegido con `METRICAS_USUARIO` y `METRICAS_CLAVE`. La [guía de observabilidad](./docs/observabilidad.md) explica qué se vigila, cómo configurar el tablero y las alertas, y qué revisar cuando llega una.

## Contribuciones

- [Reglas de trabajo](./AGENTS.md) e [historial de entregas](./CHANGELOG.md).
- [Especificaciones, contratos y evidencia](https://github.com/Taller-SW-Web/G2-Despacho-Specs).
