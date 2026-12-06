# Observabilidad y alertas

Esta guía cubre el ambiente de demo y QA, que es el despliegue de `main` en Render Free. Explica qué vigilamos, cómo está armado el monitoreo, cómo se configura y qué hacer cuando llega una alerta.

## Qué vigilamos

Vigilamos lo que siente quien usa el sistema: si responde, si responde bien, si responde rápido y si los avisos de estado le llegan a Ventas. Las métricas técnicas de la JVM sirven para diagnosticar, no disparan alertas por sí solas.

| Señal | Pregunta | Métrica | Alerta | Severidad |
|---|---|---|---|---|
| Estado | ¿Está arriba? | `process_uptime_seconds` de cada servicio | `ServicioCaido`: 3 min sin recibir métricas | Crítica |
| Errores | ¿Cuántos fallan? | `http_server_requests_seconds_count{outcome="SERVER_ERROR"}` | `ErroresDelServidorAltos`: más de 5 % de 5xx durante 5 min | Alta |
| Latencia | ¿Cuánto tarda? | p95 con `histogram_quantile` sobre `http_server_requests_seconds_bucket` | `RespuestaLenta`: p95 mayor a 2 s durante 10 min, con al menos 20 peticiones | Media |
| Tráfico | ¿Cuántos piden? | `rate(http_server_requests_seconds_count[5m])` | Sin alerta: en demo el tráfico es irregular | |
| Saturación | ¿Qué tan lleno está? | heap, `process_cpu_usage`, `hikaricp_connections_active` | Sin alerta: se usa para diagnosticar | |
| Negocio | ¿Le llegan a Ventas los cambios de estado? | `despacho_eventos_ventas{estado}`, `despacho_eventos_ventas_pendiente_antiguedad_seconds` | `AvisosAVentasFallidos` (alta) y `AvisosAVentasAtrasados` (media) | Alta / media |

La severidad sigue la matriz de prioridades de incidentes: un servicio caído impide trabajar a todos (crítica); los errores 5xx o los avisos perdidos afectan a varios usuarios y no tienen solución inmediata (alta); la lentitud deteriora el uso pero el sistema funciona (media).

Los avisos a Ventas son el síntoma de negocio. Si Gestión no logra entregar un cambio de estado, el comprador ve en Marketplace un pedido «en camino» que ya fue entregado, aunque nuestros servicios respondan 200.

### SLI, SLO y SLA

| | Valor |
|---|---|
| SLI | Porcentaje de peticiones sin error 5xx y porcentaje de peticiones que responden en menos de 2 s. No cuentan `/actuator`. |
| SLO | 99 % de peticiones sin 5xx y 95 % bajo 2 s, en una ventana de 7 días. |
| SLA | No aplica: no hay clientes con un compromiso contractual. |

El tablero muestra los dos SLI calculados sobre el rango elegido.

## Cómo está armado

```
Gateway, Gestión y Operación (Render)
  └─ /actuator/prometheus  (Basic: METRICAS_USUARIO / METRICAS_CLAVE)
        ▲ cada 60 s
Grafana Cloud · Metrics Endpoint  ──►  Prometheus del stack
                                         ├─ tablero «Despacho y entrega: salud del servicio»
                                         └─ reglas de alerta ──► correo
```

- **Métricas:** Micrometer con el registro Prometheus. Las métricas HTTP llevan la etiqueta `application` con el nombre del servicio y un histograma de latencias (25 ms a 10 s, con un límite exacto en 2 s para el SLO) del que Prometheus calcula el p95. Gestión publica además los avisos a Ventas sin confirmar, leyendo la bandeja `eventos_salientes` en cada scrape.
- **Logs:** Render guarda los logs de cada servicio. Cada línea tiene nivel, hora y contexto.
- **Trazas:** el Gateway asigna un `X-Correlation-Id` a cada petición, lo devuelve al cliente y lo reenvía a Gestión y Operación. Hace el papel del trace ID: con ese valor se sigue una petición por los tres servicios. No usamos OpenTelemetry; con tres servicios y un solo salto, el id de correlación alcanza para diagnosticar.
- **Seguridad:** `/actuator/prometheus` exige la credencial Basic. Sin `METRICAS_CLAVE` el endpoint queda cerrado. Las métricas no incluyen datos personales: las rutas usan su plantilla (`/api/v1/repartidor/despachos/{idDespacho}/entrega`), no los ids reales.

## Configuración

### 1. Render

En cada servicio (`taller_api-gateway`, `taller_servicio-gestion-despachos`, `taller_servicio-operacion-reparto`) agregar en **Environment**:

| Variable | Valor |
|---|---|
| `METRICAS_USUARIO` | `grafana` |
| `METRICAS_CLAVE` | Un valor aleatorio, por ejemplo `openssl rand -hex 24`. Puede ser el mismo en los tres. |

La clave vive solo en Render y en Grafana Cloud. No va en el código, en el `.env` versionado ni en el chat del equipo.

Para comprobarlo después del despliegue:

```bash
curl -s -o /dev/null -w "%{http_code}\n" https://taller-api-gateway.onrender.com/actuator/prometheus   # 401
curl -s -u grafana https://taller-api-gateway.onrender.com/actuator/prometheus | head   # pide la clave; muestra métricas
```

### 2. Grafana Cloud: recolección

1. Crear una cuenta gratuita en grafana.com y un stack.
2. En el stack: **Connections > Add new connection > Metrics Endpoint**.
3. Crear un scrape job por servicio. Las alertas y el tablero usan la etiqueta `application`, no el nombre del job:

| Nombre del job | URL |
|---|---|
| `despacho-gateway` | `https://taller-api-gateway.onrender.com/actuator/prometheus` |
| `despacho-gestion` | `https://taller-servicio-gestion-despachos.onrender.com/actuator/prometheus` |
| `despacho-operacion` | `https://taller-servicio-operacion-reparto.onrender.com/actuator/prometheus` |

   Autenticación **Basic** con `grafana` y la clave de Render. Intervalo de 1 minuto. **Test connection** y **Save**.

**Cuidado con las horas de Render Free.** Un scrape por minuto mantiene despiertos los servicios, y tres servicios despiertos todo el mes superan las 750 horas gratuitas del workspace. Activar los scrape jobs solo para QA, capturas y exposiciones, y desactivarlos (interruptor **Enabled** del job) al terminar.

Al pausar los scrape jobs hay que pausar también la regla `ServicioCaido` (**Alert rules > ServicioCaido > More > Pause evaluation**). Esa regla avisa justamente cuando faltan métricas, así que con los jobs apagados enviaría un correo por cada servicio. Al reactivar los jobs, esperar 5 minutos y reanudar la evaluación.

### 3. Grafana Cloud: tablero

**Dashboards > New > Import**, subir [`observabilidad/grafana/tablero-despacho.json`](../observabilidad/grafana/tablero-despacho.json) y elegir como fuente el Prometheus del stack (`grafanacloud-<stack>-prom`). El tablero sigue el orden Estado, Latencia, Tráfico, Errores, Saturación y Negocio. Antes de mostrarlo conviene generar tráfico, por ejemplo con un recorrido de la app del repartidor, para que los gráficos no aparezcan vacíos.

### 4. Grafana Cloud: alertas

1. **Alerting > Contact points**: crear `equipo-despacho` de tipo Email con los correos del equipo. **Test** para confirmar que llega.
2. **Alerting > Notification policies**: dejar `equipo-despacho` como punto de contacto por defecto.
3. **Alerting > Alert rules > New alert rule**: crear una regla gestionada por Grafana por cada alerta de [`observabilidad/grafana/reglas-alerta.yaml`](../observabilidad/grafana/reglas-alerta.yaml):
   - Consulta: el `expr` de la regla, en modo Code, con el Prometheus del stack.
   - Condición: la expresión ya trae su umbral; dejar *Threshold* en «IS ABOVE 0».
   - Carpeta `Despacho` y grupo de evaluación `despacho` cada 1 m.
   - *Pending period*: el `for` de la regla.
   - Etiqueta `severidad` y anotaciones *Summary*, *Description* y *Runbook URL* copiadas del archivo.
   - Solo en `ServicioCaido`: en *Configure no data and error handling*, *No data* = `OK`.

   Si el stack ofrece **Alert rules > More > Import**, se puede importar el archivo directamente; después revisar que cada regla tenga la etiqueta y las anotaciones.

## Guía cuando llega una alerta

Para toda alerta: abrir el tablero, ubicar el servicio afectado y anotar la hora de inicio. Esa hora es la base para calcular el MTTD y el MTTR del incidente.

### Servicio caído

**Qué significa:** Grafana Cloud lleva 3 minutos sin recibir métricas del servicio. Si es el Gateway, las apps no funcionan.

1. En Render, abrir el servicio. Ver si está **Suspended**, con un despliegue fallido o reiniciándose.
2. En **Logs**, buscar el último arranque y la excepción que lo detuvo (`APPLICATION FAILED TO START`, `OutOfMemoryError`, errores de conexión a Supabase).
3. Probar `GET /actuator/health`. Si responde 200 y la alerta sigue, revisar la clave del scrape job en Grafana (respuesta 401).
4. Recuperar: reanudar el servicio, o redesplegar el último commit bueno de `main` (**Actions > CI/CD backend > Run workflow**).
5. Confirmar que llega el correo de resolución y que `¿Está arriba?` vuelve a verde.

### Errores del servidor altos

**Qué significa:** más del 5 % de las respuestas del servicio son 5xx durante 5 minutos.

1. En el tablero, ver si el error empezó justo después de un despliegue (comparar con **Events** del servicio en Render).
2. En los logs del servicio, filtrar por nivel `ERROR` o `WARN` y ubicar la ruta y el `correlacion=`.
3. Buscar ese id en los logs del Gateway (`Correlación: <id>`) para ver la petición completa: ruta, estado y duración.
4. Causas frecuentes: Supabase no responde (pool agotado en el panel de saturación), Seguridad (G7) caída o una dependencia externa (Productos, Ventas) que devuelve error.
5. Si fue un despliegue, volver al commit anterior. Si es una dependencia externa, avisar a ese grupo con el id de correlación y la hora en UTC.

### Respuesta lenta

**Qué significa:** el p95 de alguna ruta supera 2 s durante 10 minutos. El sistema funciona, pero lento.

1. En «¿Cuánto tarda?», identificar el servicio; en Explore, agregar `uri` al `sum by` de la consulta para ver qué ruta es la lenta.
2. Revisar saturación: un pool de base al 100 % (máximo 2 conexiones en Render) o el heap cerca del límite explican la mayoría de los casos.
3. Descartar un arranque en frío: justo después de despertar, las primeras peticiones son lentas y el p95 baja solo en unos minutos.

### Avisos a Ventas fallidos o atrasados

**Qué significa:** hay cambios de estado que Ventas no confirmó. El comprador ve un estado desactualizado en Marketplace.

1. Ver los eventos afectados en la base de Gestión:

   ```sql
   SELECT id, despacho_id, tipo_evento, estado_envio, intentos_envio, ultimo_error, creado_en
   FROM eventos_salientes
   WHERE destino = 'VENTAS' AND estado_envio IN ('PENDIENTE', 'ENVIO_FALLIDO')
   ORDER BY creado_en;
   ```

2. En los logs de Gestión, buscar fallos al pedir el token de servicio o al llamar a Ventas. Un 401 o 403 apunta al token (G7); un tiempo agotado o 5xx, a Ventas.
3. Avisar a Ventas con el `idEvento` y la hora en UTC. Sin datos personales del pedido.
4. Cuando Ventas confirme que su webhook funciona, reenviar los eventos en `ENVIO_FALLIDO` con `POST /api/v1/despachos/{idDespacho}/eventos-ventas/{idEvento}/reenvio` (rol `GESTOR_DESPACHO`). El `idEvento` no cambia, así que Ventas no lo duplica.
5. La alerta se resuelve cuando no quedan eventos fallidos ni pendientes viejos.

## Prueba de una alerta completa en QA

Demuestra el ciclo detección, aviso, diagnóstico y recuperación con la alerta `ServicioCaido` sobre Operación, que es el servicio con menos impacto en una demo.

1. Activar los tres scrape jobs y esperar 5 minutos con los tres servicios en «¿Está arriba?».
2. Anotar la hora (UTC) y suspender `taller_servicio-operacion-reparto` en Render (**Settings > Suspend Web Service**).
3. Esperar: el recuadro de Operación desaparece de «¿Está arriba?» y, a los 3 minutos sin métricas, la regla pasa a *Firing*. El correo llega menos de un minuto después.
4. Diagnosticar siguiendo [Servicio caído](#servicio-caído): Render muestra el servicio suspendido.
5. Reanudar el servicio (**Resume Web Service**). En Render Free arranca en frío: cuenta unos 2 a 3 minutos hasta que Spring Boot queda listo.
6. Esperar el correo de resolución. Grafana agrupa las notificaciones cada 5 minutos, así que llega hasta 5 minutos después de que la regla vuelve a *Normal*.
7. Registrar los tiempos: MTTD = hora del correo de alerta − hora de suspensión; MTTR = hora en que el servicio vuelve a responder − hora de suspensión.

Evidencias que se guardan: la regla configurada, el panel en rojo, el correo de alerta, la vista de Render, el panel de nuevo en verde y el correo de resolución. La ejecución del 6 de diciembre de 2026 está en [evidencias/hito-6-observabilidad](./evidencias/hito-6-observabilidad/README.md).

### Post-mortem

Después de la prueba, o de un incidente real, completar en el informe del hito, sin culpables:

| Campo | Contenido |
|---|---|
| Qué pasó | Servicio, síntoma y hora de inicio en UTC. |
| Impacto | Quién no pudo hacer qué y durante cuánto tiempo. |
| Detección | Qué alerta avisó y el MTTD. |
| Resolución | Qué se hizo y el MTTR. |
| Causa raíz | Por qué ocurrió. |
| Aprendizaje | Qué cambiamos: una regla, un umbral, el código o esta guía. |

Si una alerta suena sin un problema real, ajustar el umbral o el *pending period*, y anotar el cambio y el motivo en esta guía.
