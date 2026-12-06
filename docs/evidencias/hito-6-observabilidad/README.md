# Evidencia de observabilidad y alertas (Hito 6)

Esta carpeta reúne la evidencia de monitoreo y alertas del módulo de Despacho en el ambiente de demo y QA (despliegue de `main` en Render Free). La configuración y la guía completa están en [`docs/observabilidad.md`](../../observabilidad.md).

Horas en hora de Lima (UTC-5), con la hora UTC entre paréntesis cuando sirve para cruzar con los logs.

## Resumen de entregables

| Entregable | Dónde está |
|---|---|
| Qué vigilar en el ambiente de demo | [Qué vigilamos](../../observabilidad.md#qué-vigilamos) y [SLI, SLO y SLA](../../observabilidad.md#sli-slo-y-sla) en la guía |
| Vista de monitoreo | [Panel público en Grafana Cloud](https://bronzehalibut3488.grafana.net/public-dashboards/2f911e66582544d7b0da61a78133f2a6) y su definición en [`tablero-despacho.json`](../../../observabilidad/grafana/tablero-despacho.json) |
| Avisos | 5 reglas en Grafana Cloud que avisan por correo al punto de contacto `equipo-despacho`; definición en [`reglas-alerta.yaml`](../../../observabilidad/grafana/reglas-alerta.yaml) |
| Alerta completa en QA | [Prueba del 6 de diciembre](#prueba-de-una-alerta-completa) |
| Capturas de la regla y del aviso recibido | [Capturas](#capturas) 2, 5 a 8, 10 y 12 |
| Evidencia de recuperación | [Capturas](#capturas) 10 a 13 |
| Evidencia de diagnóstico | [Diagnóstico](#diagnóstico) |
| Guía corta de qué revisar | [Guía corta](#guía-corta-cuando-llega-una-alerta) |

## Qué se configuró

- **Métricas:** Gateway, Gestión y Operación exponen `/actuator/prometheus`, protegido con usuario y clave. Grafana Cloud las lee cada minuto.
- **Tablero:** «Despacho y entrega: salud del servicio». Tiene el SLO a la vista, las cuatro señales (latencia, tráfico, errores y saturación), las rutas más usadas y una fila de negocio con los avisos de estado a Ventas.
- **Reglas:** todas en la carpeta `Despacho`, grupo `despacho`, evaluadas cada minuto.

| Regla | Qué detecta | Severidad |
|---|---|---|
| `ServicioCaido` | Un servicio deja de enviar métricas durante 3 minutos | Crítica |
| `ErroresDelServidorAltos` | Más de 5 % de respuestas 5xx durante 5 minutos | Alta |
| `AvisosAVentasFallidos` | Un cambio de estado no llegó a Ventas tras agotar los reintentos | Alta |
| `RespuestaLenta` | p95 mayor a 2 s durante 10 minutos, con al menos 20 peticiones | Media |
| `AvisosAVentasAtrasados` | Un aviso a Ventas lleva más de 10 minutos pendiente | Media |

Cada correo trae un resumen, qué revisar y un enlace a la sección de la guía que corresponde a esa alerta.

## Prueba de una alerta completa

Se simuló la caída de `servicio-operacion-reparto` suspendiéndolo en Render. Se eligió Operación porque es el servicio con menos impacto en la demo: el Gateway y Gestión siguieron respondiendo.

### Línea de tiempo

| Hora Lima (UTC) | Qué pasó | Fuente |
|---|---|---|
| 12:59:56 (17:59:56) | Se suspende Operación en Render | Evento `service_suspended` de Render |
| 13:03:10 (18:03:10) | `ServicioCaido` pasa a *Alerting* para `servicio-operacion-reparto` | Historial de la regla |
| 13:03:48 (18:03:48) | Llega el correo `[FIRING:1] ServicioCaido Despacho (servicio-operacion-reparto critica)` | Correo de Grafana |
| 13:05 | Diagnóstico: Render muestra el servicio suspendido, y `/actuator/health` responde «This service has been suspended by its owner.» | Render |
| 13:06:08 (18:06:08) | Se reanuda el servicio | Evento `service_resumed` de Render |
| 13:09:20 (18:09:20) | Operación termina de arrancar: `Started ServicioOperacionRepartoApplication in 138.5 seconds` | Logs de Render |
| 13:10:10 (18:10:10) | `ServicioCaido` vuelve a *Normal* | Historial de la regla |
| 13:13:48 (18:13:48) | Llega el correo `[RESOLVED] ServicioCaido Despacho (servicio-operacion-reparto critica)` | Correo de Grafana |

### Tiempos

| Indicador | Valor | Cómo se calcula |
|---|---|---|
| MTTD | 3 min 52 s | Correo de alerta − suspensión |
| Tiempo de diagnóstico | 2 min 20 s | Reanudación − correo de alerta |
| MTTR | 9 min 24 s | Servicio otra vez arriba − suspensión |
| Confirmación de recuperación | 50 s | Regla en *Normal* − servicio arriba |

El MTTD es el esperado: la regla espera 3 minutos sin métricas para no confundir el arranque en frío de Render con una caída, y Grafana envió el correo 38 segundos después de detectarla.

### Capturas

1. Las 5 reglas en estado *Normal* antes de la prueba.

   ![Reglas en Normal](capturas/01-reglas-normal.jpg)

2. Configuración de `ServicioCaido`: consulta, umbral, punto de contacto, severidad y enlace a la guía.

   ![Regla ServicioCaido](capturas/02-regla-serviciocaido.jpg)

3. Tablero antes de la prueba: los tres servicios arriba.

   ![Tablero antes](capturas/03-tablero-antes.jpg)

4. Tablero durante la caída: Operación desaparece de «¿Está arriba?».

   ![Tablero durante la caída](capturas/04-tablero-durante.jpg)

5. Lista de reglas con `ServicioCaido` en *Firing*.

   ![Regla en Firing](capturas/05-reglas-firing.jpg)

6. Instancia de la alerta con las etiquetas `application=servicio-operacion-reparto` y `severidad=critica`, dirigida a `equipo-despacho`.

   ![Instancia en Alerting](capturas/06-instancia-alerting.jpg)

7. Correo de alerta recibido.

   ![Correo de alerta](capturas/07-correo-firing-encabezado.jpg)

8. Cuerpo del correo con el resumen y qué revisar.

   ![Detalle del correo](capturas/08-correo-firing-detalle.jpg)

9. Diagnóstico en Render: el servicio aparece suspendido.

   ![Render con el servicio suspendido](capturas/09-render-suspendido.jpg)

10. Historial de la regla: *Normal* → *Alerting* a las 13:03:10 y *Alerting* → *Normal* a las 13:10:10.

    ![Historial de la regla](capturas/10-historial-regla.jpg)

11. Tablero después de la recuperación: los tres servicios otra vez arriba.

    ![Tablero después](capturas/11-tablero-despues.jpg)

12. Correo de resolución recibido.

    ![Correo de resolución](capturas/12-correo-resolved.jpg)

13. Render con el servicio en *Live* y los eventos de suspensión y reanudación.

    ![Render con el servicio reanudado](capturas/13-render-reanudado.jpg)

## Diagnóstico

### En la prueba

El correo nombró el servicio afectado y apuntó a la guía de [Servicio caído](../../observabilidad.md#servicio-caído). Siguiendo sus pasos:

1. **Render:** Operación aparecía como *Suspended by you* (captura 9).
2. **Salud del servicio:** `GET https://taller-servicio-operacion-reparto.onrender.com/actuator/health` devolvía la página de Render «This service has been suspended by its owner.», no la respuesta de Spring.
3. **Conclusión:** caída por suspensión del servicio, no por un error de la aplicación. La acción fue reanudarlo.
4. **Arranque:** en los logs de Render se ve el arranque en frío completo, desde el banner de Spring Boot (13:07:11) hasta `Started … in 138.5 seconds` (13:09:20). Ese arranque ocupa la mayor parte del MTTR.

### Seguir una petición con el id de correlación

El Gateway asigna un `X-Correlation-Id` a cada petición y lo reenvía a los servicios, que lo escriben en sus logs. Así se siguió una cotización real pedida durante la prueba:

```text
# Gateway
2026-12-06T18:13:47.784Z  INFO [api-gateway] FiltroCorrelacion : Solicitud POST /api/v1/cotizaciones finalizada con estado 200 en 421 ms. Correlación: 36574278-63b4-4f81-a069-edb68245b80d

# Gestión, misma correlación
2026-12-06T18:13:47.671Z  WARN [servicio-gestion-despachos] ClienteDatosFisicosHttp : Falló la consulta física de Productos. correlacion=36574278-63b4-4f81-a069-edb68245b80d motivo=consulta_http_fallida estado_productos=null duracion_ms=62
2026-12-06T18:13:47.672Z  WARN [servicio-gestion-despachos] ClienteDatosFisicosHttp : Se usaron datos físicos temporales. correlacion=36574278-63b4-4f81-a069-edb68245b80d motivo=consulta_http_fallida cantidad_skus=2
```

La cotización respondió 200 al cliente, pero el id de correlación muestra que Gestión no pudo consultar los datos físicos de los productos y cotizó con datos temporales. Como el fallo está en una dependencia externa (el módulo de Productos), corresponde avisar a ese grupo con el id de correlación y la hora en UTC.

## Ajuste de reglas

Mientras se preparaba la prueba, `RespuestaLenta` pasó a *Pending* para el Gateway sin un problema real. El p95 era 2,81 s, pero con solo 0,75 peticiones por minuto: una sola respuesta lenta (la primera después de que Render despertara un servicio) bastaba para mover el p95. Se ajustó la regla para exigir al menos 20 peticiones en 10 minutos antes de evaluar el p95. El cambio está en Grafana y en [`reglas-alerta.yaml`](../../../observabilidad/grafana/reglas-alerta.yaml).

## Post-mortem

| Campo | Contenido |
|---|---|
| Qué pasó | `servicio-operacion-reparto` dejó de responder a las 12:59:56 del 6 de diciembre de 2026 (17:59:56 UTC). |
| Impacto | Durante 9 min 24 s, la app del repartidor y el monitoreo de flota no pudieron consultar ni registrar operaciones de campo. El Gateway y Gestión siguieron respondiendo. |
| Detección | `ServicioCaido` (crítica) avisó por correo en 3 min 52 s. |
| Resolución | Se reanudó el servicio en Render. Volvió a responder a los 9 min 24 s; Grafana confirmó la recuperación 50 s después. |
| Causa raíz | Suspensión manual del servicio en Render, hecha a propósito para la prueba de QA. |
| Qué funcionó | La alerta llegó con el servicio correcto en el asunto, la severidad y el enlace a la guía; el diagnóstico tomó poco más de 2 minutos. |
| Qué mejorar | 1. El arranque en frío de Render Free (138,5 s) ocupa la mayor parte del MTTR: antes de una exposición, despertar los servicios y mantener activos los scrape jobs. 2. El correo de resolución llegó 3 min 38 s después de que la regla volvió a *Normal*, porque Grafana agrupa las notificaciones cada 5 minutos; si se quiere un aviso más rápido, bajar el *group interval* de la política a 1 minuto. 3. Al pausar los scrape jobs para ahorrar horas de Render, pausar también `ServicioCaido`, que si no avisaría de los tres servicios. |

## Guía corta: cuando llega una alerta

| Alerta | Qué revisar primero | Cómo se recupera |
|---|---|---|
| `ServicioCaido` | Estado y eventos del servicio en Render; `/actuator/health` | Reanudar el servicio o redesplegar el último commit bueno de `main` |
| `ErroresDelServidorAltos` | Panel «¿Cuántos fallan?» y logs con `ERROR`; seguir el id de correlación desde el Gateway | Revertir el último despliegue si el error empezó con él, o avisar al grupo de la dependencia que falla |
| `RespuestaLenta` | Panel «¿Cuánto tarda?» y saturación (pool de la base y memoria) | Descartar un arranque en frío; si se repite, revisar la ruta lenta |
| `AvisosAVentasFallidos` | Tabla `eventos_salientes` con `estado_envio = 'ENVIO_FALLIDO'` | Confirmar con Ventas y reenviar el evento con el endpoint de reenvío |
| `AvisosAVentasAtrasados` | Logs de Gestión al llamar a Ventas o al pedir el token de servicio | Avisar a Ventas antes de que el evento quede fallido |

Los pasos completos de cada alerta están en la [guía de observabilidad](../../observabilidad.md#guía-cuando-llega-una-alerta).
