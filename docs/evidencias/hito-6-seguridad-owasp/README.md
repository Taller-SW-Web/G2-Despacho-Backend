# Evidencia de pruebas de seguridad y desarrollo seguro OWASP (Hito 6)

Esta carpeta consolida el **informe de pruebas de seguridad y desarrollo seguro (QA)** del módulo de Despacho y Entrega a Domicilio bajo el estándar **OWASP Top 10:2025 (8.ª edición)**, abarcando tanto el **Backend** (`G2-Despacho-Backend`) como el **Frontend** (`G2-Despacho-Frontend`).

- **Responsable QA:** Gerardo (Líder del equipo y Calidad)
- **Fecha de ejecución y auditoría:** 7 de diciembre de 2026 (hora de Lima, UTC-5)
- **Configuración de seguridad CI/CD:** [`docs/despliegue.md`](../../despliegue.md#revisión-de-seguridad)

---

## 1. Resumen ejecutivo y alcance

Se combinaron **4 capas complementarias de verificación de seguridad** siguiendo el enfoque *Shift Left Security* (SAST + SCA en CI/CD y DAST + pruebas dinámicas en ejecución):

1. **DAST (caja negra en ejecución) con OWASP ZAP:** escaneo oficial sobre las dos SPAs desplegadas en Vercel y el API Gateway en Render, seguido de **remediación real de cabeceras HTTP de seguridad y CSP** (*Antes vs. Después*).
2. **Pruebas dinámicas de seguridad API con Bruno:** ejecución de **8 casos de prueba de ataque controlado** contra los servicios desplegados en Render (**8/8 aprobados · 100 %**).
3. **Suite automatizada de seguridad con JUnit 5 + Testcontainers:** ejecución focalizada de **19 clases de pruebas de seguridad** en los 3 microservicios Java (**68/68 aprobados · 100 %**).
4. **Auditoría de Desarrollo Seguro en CI/CD (SAST, SCA, Secretos e Imágenes/SBOM):** verificación en verde de **CodeQL**, **OWASP Dependency-Check**, **`npm audit` + firmas**, **Trivy (+ CycloneDX SBOM)** y **Gitleaks** en ambos repositorios, junto con **3 remediaciones reales previas** y la estabilización del pipeline de imágenes Docker.

### Resumen de entregables y evidencias

| Entregable | Dónde está |
|---|---|
| Matriz de cobertura OWASP Top 10:2025 | [Sección 3](#3-matriz-de-cobertura-owasp-top-102025) |
| DAST OWASP ZAP (Antes vs. Después) y cabeceras HTTP | [Sección 4.1](#41-pruebas-dast-con-owasp-zap--antes-vs-después) y [`reportes/zap-*.txt`](reportes/) |
| Casos de prueba dinámicos API en Bruno (8/8) | [Sección 4.2](#42-pruebas-dinámicas-de-seguridad-api-con-bruno-caja-negra--8--8-pasó) y [capturas 1–8](#capturas-bruno-cp-seg-01-a-cp-seg-08) |
| Suite automatizada JUnit 5 de seguridad (68/68) | [Sección 4.3](#43-suite-automatizada-de-seguridad-junit-5--testcontainers--68--68-pasó) y [`reportes/junit-*.txt`](reportes/) |
| Auditoría DevSecOps CI/CD (SAST, SCA, Secretos, Trivy/SBOM) | [Sección 4.4](#44-desarrollo-seguro-en-cicd-sast-sca-secretos-e-imágenes-docker) y [capturas 9–20](#capturas-cicd-y-codeql-backend-y-frontend) |
| Hallazgos, falsos positivos y riesgos residuales | [Sección 5](#5-hallazgos-y-defectos-por-severidad-y-estado) y [Sección 7](#7-riesgos-residuales-y-recomendaciones) |
| Conclusiones y recomendación Go / No-Go | [Sección 8](#8-conclusiones-y-recomendación-go--no-go) |

---

## 2. Entorno y versiones probadas

| Componente | Entorno / URL probada | Versión / Commit auditado |
|---|---|---|
| **API Gateway** | `https://taller-api-gateway.onrender.com` (Render) | `main` (`6f00cbf`, `CI/CD backend #205`) · `develop` (`63a97c0`, PR #118) |
| **Gestión de Despachos** | `https://taller-servicio-gestion-despachos.onrender.com` (Render) | `main` (`6f00cbf`) |
| **Operación de Reparto** | `https://taller-servicio-operacion-reparto.onrender.com` (Render) | `main` (`6f00cbf`) |
| **Frontend Administrativo** | `https://despacho-administrativo.vercel.app` (Vercel) | Antes de cabeceras → Después: `main` (`9e8c30b` / commit `7b16f13`) |
| **Frontend Repartidor (PWA)** | `https://despacho-repartidor.vercel.app` (Vercel) | Antes de cabeceras → Después: `main` (`9e8c30b` / commit `7b16f13`) |

**Herramientas estándar utilizadas:** OWASP ZAP (`ghcr.io/zaproxy/zaproxy:stable` en Docker), Bruno (colección `Seguridad OWASP Despacho`), JUnit 5 / Maven (`./mvnw`) + Testcontainers (PostgreSQL/PostGIS), GitHub CodeQL (`4.39.5`), OWASP Dependency-Check (`13.0.0`), `npm audit` + `npm audit signatures`, Trivy (`0.76.2`, SBOM CycloneDX) y Gitleaks (`8.30.1`).

---

## 3. Matriz de cobertura OWASP Top 10:2025

Aunque el hito solicita evidenciar **al menos 2 riesgos OWASP**, la auditoría acredita controles y pruebas verificables sobre **7 categorías del OWASP Top 10:2025** (más 1 categoría adicional rastreada como hallazgo medio en CodeQL):

| Categoría OWASP Top 10:2025 | Control de desarrollo seguro | Prueba / Herramienta QA | Resultado |
|---|---|---|---|
| **A01 — Broken Access Control** | Enmascaramiento de microservicios detrás de `X-Despacho-Interno` (`404`), *deny by default* (`anyExchange().denyAll()`), RBAC/perfil vinculado y revocación por baja (`403`), `/actuator/prometheus` con Basic Auth | Bruno (`CP-SEG-03, 04, 05, 08`), JUnit 5 (`FiltroAccesoInternoTests`, `AccesoPerfilRepartidorHttpTests`, `AccesoMetricasTests`), Smoke test CI | **Aprobado** |
| **A02 — Security Misconfiguration** | Cabeceras HTTP de seguridad en Vercel (`CSP`, `X-Frame-Options: DENY`, `nosniff`, `Permissions-Policy`, `Referrer-Policy`, `COOP`), CORS estricto por lista blanca en Gateway, límite de tamaño de solicitud (`413`), sin secretos en código | OWASP ZAP (*Antes vs. Después*), Bruno (`CP-SEG-05, 06`), JUnit 5 (`FiltroTamanoSolicitudTests`), Gitleaks | **Aprobado** *(5 alertas ZAP corregidas por app)* |
| **A03 — Software Supply Chain Failures** | Auditoría bloqueante de dependencias Maven (`CVSS >= 7`) y npm (`high/critical`), escaneo de imágenes Docker con Trivy y generación de SBOM CycloneDX | OWASP Dependency-Check, `npm audit`, Trivy (CI/CD) + remediaciones reales (DOMPurify → Scalar; React Router `7.18.7`) | **Aprobado** (`0` bloqueantes) |
| **A05 — Injection** | `Content-Security-Policy` con `script-src 'self'` contra XSS, consultas parametrizadas (`JdbcClient`/Spring), validación de entradas y análisis estático SAST | OWASP ZAP, Bruno (`CP-SEG-07`), CodeQL SAST (`java-kotlin`, `javascript-typescript`) + remediación `js/polynomial-redos` | **Aprobado** *(0 críticos/altos)* |
| **A07 — Authentication Failures** | IdP externo (G7 Seguridad) con OIDC/JWKS, validación JWT `RS256` (firma, algoritmo, emisor, audiencia, expiración), rechazo de `alg: none`, MFA para gestor, sesión en memoria en Frontend | Bruno (`CP-SEG-01, 02, 07`), JUnit 5 (`ValidadorTokenDespachoTests`, `DescubrimientoJwtTests`, `IntegracionJwtSeguridadTests`), Smoke test CI | **Aprobado** |
| **A08 — Software or Data Integrity Failures** | Actions fijadas por SHA de commit, binarios de `gitleaks` y `trivy` verificados con `sha256sum`, `npm audit signatures`, `contents: read` y `persist-credentials: false`, CodeQL sobre workflows | CodeQL `actions` (`0` hallazgos), `npm audit signatures`, Gitleaks | **Aprobado** |
| **A09 — Security Logging & Alerting Failures** | Trazabilidad con `X-Correlation-Id`, alertas Prometheus/Grafana (`hito-6-observabilidad`), revisión SAST de registros de auditoría | CodeQL `java-kotlin` (Code scanning) | **Con riesgo residual medio** *(3 alertas `java/log-injection` identificadas, ver §7)* |
| **A10 — Mishandling of Exceptional Conditions** | Respuestas de error normalizadas en RFC 7807 (`application/problem+json`) con códigos genéricos y sin *stack traces* ni filtración de arquitectura interna | Bruno (`CP-SEG-01` a `08`), JUnit 5 (`FiltroAccesoInternoTests`, `FiltroTamanoSolicitudTests`) | **Aprobado** |

---

## 4. Resultados por tipo de prueba y capa

### 4.1 Pruebas DAST con OWASP ZAP — Antes vs. Después

Se ejecutó **OWASP ZAP Baseline Scan** mediante la imagen oficial de Docker contra el API Gateway (único punto de entrada público del backend; Gestión y Operación se validan contra bypass directo en §4.2) y contra las dos aplicaciones frontend en Vercel.

**Comandos ejecutados (reproducibles):**

```powershell
# Escaneo ANTES (Admin, Repartidor y API Gateway)
docker run --rm -v "${PWD}\tmp\zap-antes:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable `
  zap-baseline.py -t https://despacho-administrativo.vercel.app -r zap-admin-antes.html -J zap-admin-antes.json -I
docker run --rm -v "${PWD}\tmp\zap-antes:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable `
  zap-baseline.py -t https://despacho-repartidor.vercel.app -r zap-repartidor-antes.html -J zap-repartidor-antes.json -I
docker run --rm -v "${PWD}\tmp\zap-antes:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable `
  zap-baseline.py -t https://taller-api-gateway.onrender.com/actuator/health -r zap-gateway-antes.html -J zap-gateway-antes.json -I

# Verificación de cabeceras y re-escaneo DESPUÉS (tras desplegar cabeceras en Vercel)
curl.exe -I https://despacho-administrativo.vercel.app
docker run --rm -v "${PWD}\tmp\zap-despues:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable `
  zap-baseline.py -t https://despacho-administrativo.vercel.app -r zap-admin-despues.html -J zap-admin-despues.json -I
docker run --rm -v "${PWD}\tmp\zap-despues:/zap/wrk:rw" ghcr.io/zaproxy/zaproxy:stable `
  zap-baseline.py -t https://despacho-repartidor.vercel.app -r zap-repartidor-despues.html -J zap-repartidor-despues.json -I
```

#### Resultado en Backend (API Gateway)
- **Hallazgos:** `0` High · `0` Medium · `0` Low · `1` Informational (`Non-Storable Content`, ID `10049`).
- **Análisis:** Spring Security WebFlux protege por defecto las cabeceras de respuesta del Gateway. La nota informativa `Non-Storable Content` confirma que `Cache-Control` impide el almacenamiento en caché de respuestas de la API en proxies públicos, lo cual es el comportamiento esperado y seguro.
- **Evidencia:** [`reportes/zap-gateway-antes.txt`](reportes/zap-gateway-antes.txt).

#### Resultado en Frontend (Administrativo y Repartidor) — Antes vs. Después

En el escaneo **ANTES**, ambas aplicaciones en Vercel presentaron **0 High · 4 Medium · 4 Low · 4 Informational**.  
Para remediarlo, se incorporaron las cabeceras HTTP de seguridad en `apps/despacho-administrativo/vercel.json` y `apps/despacho-repartidor/vercel.json` (`G2-Despacho-Frontend`, rama `fix/seguridad-cabeceras-owasp`, commit `7b16f13`, desplegado en `main` en `9e8c30b`):

- `Content-Security-Policy`: `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com data:; img-src 'self' data: blob: https://tile.openstreetmap.org https://*.supabase.co; connect-src 'self' https://taller-api-gateway.onrender.com https://*.supabase.co; frame-ancestors 'none'; base-uri 'self'; form-action 'self'; object-src 'none'` *(en Repartidor además `worker-src 'self'; manifest-src 'self'` para PWA)*
- `X-Frame-Options: DENY`
- `X-Content-Type-Options: nosniff`
- `Referrer-Policy: strict-origin-when-cross-origin`
- `Permissions-Policy`: `camera=(), microphone=(), geolocation=()` en Administrativo y `camera=(self), microphone=(), geolocation=()` en Repartidor *(para captura de evidencia fotográfica)*
- `Cross-Origin-Opener-Policy: same-origin`

**Comparativa verificada (aplicable por igual a Administrativo y Repartidor):**

| Alerta OWASP ZAP (ID / CWE) | Riesgo | OWASP 2025 | ANTES | DESPUÉS | Acción / Justificación |
|---|---|---|---|---|---|
| Content Security Policy (CSP) Header Not Set (`10038` / CWE-693) | Medium | A02 / A05 | Presente | **Eliminada** | `CSP` activa con `script-src 'self'` (bloquea scripts XSS inyectados) |
| Missing Anti-clickjacking Header (`10020` / CWE-1021) | Medium | A02 | Presente | **Eliminada** | `X-Frame-Options: DENY` + `frame-ancestors 'none'` |
| X-Content-Type-Options Header Missing (`10021` / CWE-693) | Low | A02 | Presente | **Eliminada** | `X-Content-Type-Options: nosniff` |
| Permissions Policy Header Not Set (`10063` / CWE-693) | Low | A02 | Presente | **Eliminada** | `Permissions-Policy` restringida por app |
| Cross-Origin-Opener-Policy Header Missing (`90004` / CWE-693) | Low | A02 | Presente | **Eliminada** | `Cross-Origin-Opener-Policy: same-origin` |
| CSP: `style-src unsafe-inline` (`10055` / CWE-693) | Medium | A02 / A05 | *(sin CSP)* | Residual | Requerido por Mantine UI y Leaflet en SPA estática; `script-src` permanece en `'self'` |
| Cross-Domain Misconfiguration (`10098` / CWE-264) | Medium | A02 | Presente | Falso positivo / bajo | `Access-Control-Allow-Origin: *` de Vercel solo en assets estáticos públicos; CORS de datos vive en Gateway |
| Sub Resource Integrity Missing (`90003` / CWE-345) | Medium | A08 | Presente | Residual | Google Fonts sirve CSS dinámico por navegador y no soporta hash SRI fijo |
| Cross-Origin-Embedder-Policy Missing (`90004` / CWE-693) | Low | A02 | Presente | Residual | Exigir `COEP: require-corp` bloquearía los tiles externos de OpenStreetMap (F-01) |

- **Impacto cuantitativo por app:** **5 alertas accionables eliminadas por completo**; alertas **Low** reducidas de **4 → 1 (−75 %)**; protección activa contra XSS (`script-src 'self'`) y clickjacking (`DENY` + `frame-ancestors 'none'`).
- **Reportes crudos verificados:**
  - Antes: [`zap-admin-antes.txt`](reportes/zap-admin-antes.txt) · [`zap-repartidor-antes.txt`](reportes/zap-repartidor-antes.txt) · [`zap-gateway-antes.txt`](reportes/zap-gateway-antes.txt)
  - Después: [`zap-admin-despues.txt`](reportes/zap-admin-despues.txt) · [`zap-repartidor-despues.txt`](reportes/zap-repartidor-despues.txt) · [`headers-admin-despues.txt`](reportes/headers-admin-despues.txt)

---

### 4.2 Pruebas dinámicas de seguridad API con Bruno (Caja negra) · **8 / 8 Pasó**

Se diseñó y ejecutó la colección **`Seguridad OWASP Despacho`** en **Bruno** con aserciones automatizadas (`Assert`) directamente contra los tres servicios desplegados en Render, verificando control de acceso, rechazo de JWT forjados, enmascaramiento de microservicios, CORS, resistencia a payloads de inyección y ausencia de *stack traces*:

| ID | Riesgo OWASP 2025 | Precondición | Pasos y datos de entrada | Resultado esperado | Resultado obtenido | Estado |
|---|---|---|---|---|---|---|
| **CP-SEG-01** | **A07** Auth Failures | Gateway activo en Render | `GET /api/v1/zonas` sin cabecera `Authorization` | `401` y `code = DESP_ERROR_TOKEN_INVALIDO`, sin *stack trace* | `401 Unauthorized` (`196 ms`), RFC 7807 con `correlationId` | **Pasó** |
| **CP-SEG-02** | **A07** Auth Failures | Gateway activo en Render | `GET /api/v1/zonas` con `Bearer` JWT sin firma forjado (`header: {"alg":"none","typ":"JWT"}`, `payload: {"sub":"atacante","roles":["GESTOR_DESPACHO"]}`, firma vacía) | `401` y `code = DESP_ERROR_TOKEN_INVALIDO` (rechazo de `alg: none`) | `401 Unauthorized` (`220 ms`), respuesta genérica idéntica | **Pasó** |
| **CP-SEG-03** | **A01** Access Control / **A10** | Gestión activo en Render | `GET /api/v1/zonas` directo a `servicio-gestion-despachos` enviando `X-Despacho-Interno: secreto-falso-atacante` | `404` y `code = DESP_ERROR_RUTA_NO_ENCONTRADA` sin revelar Gateway | `404 Not Found` (`627 ms`), `DESP_ERROR_RUTA_NO_ENCONTRADA` | **Pasó** |
| **CP-SEG-04** | **A01** Access Control | Operación activo en Render | `GET /api/v1/jornadas` directo a `servicio-operacion-reparto` sin cabecera interna | `404` y `code = DESP_ERROR_RUTA_NO_ENCONTRADA` | `404 Not Found` (`275 ms`), `DESP_ERROR_RUTA_NO_ENCONTRADA` | **Pasó** |
| **CP-SEG-05** | **A01 / A02** | Gateway activo con métricas habilitadas | `GET /actuator/prometheus` sin credenciales Basic | `401` o `403` (métricas no públicas) | `401 Unauthorized` (`225 ms`), `DESP_ERROR_TOKEN_INVALIDO` | **Pasó** |
| **CP-SEG-06** | **A02** Misconfiguration | Gateway activo con CORS de producción | `OPTIONS /api/v1/zonas` con `Origin: https://sitio-atacante.example` y `Access-Control-Request-Method: GET` | `403 Forbidden` sin `Access-Control-Allow-Origin` | `403 Forbidden` (`214 ms`, `0 B`), origen bloqueado | **Pasó** |
| **CP-SEG-07** | **A05** Injection / **A10** | Gateway y G7 Seguridad activos | `POST /api/v1/auth/login` con JSON `{"correo":"' OR '1'='1","contrasena":"<script>alert(1)</script>"}` | Rechazo controlado (ni `200` ni `500`), mensaje genérico sin *stack trace* | `401 Unauthorized` (`1.17 s`), `code = CREDENCIALES_INVALIDAS`, `"El correo o la contraseña no son correctos."` | **Pasó** |
| **CP-SEG-08** | **A01 / A10** | Gateway activo en Render | `GET /admin/debug` (ruta fuera del contrato, regla `anyExchange().denyAll()`) | `401` o `403`, sin filtrar rutas internas | `401 Unauthorized` (`332 ms`), `DESP_ERROR_TOKEN_INVALIDO` | **Pasó** |

#### Capturas Bruno (`CP-SEG-01` a `CP-SEG-08`)

1. `CP-SEG-01` — Petición sin token al Gateway (`401`).

   ![CP-SEG-01 Sin token Gateway](capturas/01-bruno-cp-seg-01-sin-token.png)

2. `CP-SEG-02` — Rechazo de JWT falsificado con `alg: none` (`401`).

   ![CP-SEG-02 JWT alg none](capturas/02-bruno-cp-seg-02-jwt-alg-none.png)

3. `CP-SEG-03` — Intento de bypass directo a Gestión con cabecera `X-Despacho-Interno` falsa (`404`).

   ![CP-SEG-03 Bypass Gestión](capturas/03-bruno-cp-seg-03-bypass-gestion.png)

4. `CP-SEG-04` — Intento de bypass directo a Operación sin cabecera interna (`404`).

   ![CP-SEG-04 Bypass Operación](capturas/04-bruno-cp-seg-04-bypass-operacion.png)

5. `CP-SEG-05` — Bloqueo de `/actuator/prometheus` sin credenciales Basic (`401`).

   ![CP-SEG-05 Métricas sin clave](capturas/05-bruno-cp-seg-05-metricas-sin-clave.png)

6. `CP-SEG-06` — Bloqueo CORS ante origen malicioso (`403 Forbidden`).

   ![CP-SEG-06 CORS malicioso](capturas/06-bruno-cp-seg-06-cors-malicioso.png)

7. `CP-SEG-07` — Rechazo controlado con mensaje genérico ante payload SQLi y XSS en login (`401`).

   ![CP-SEG-07 Login SQLi y XSS](capturas/07-bruno-cp-seg-07-login-sqli-xss.png)

8. `CP-SEG-08` — Rechazo *deny by default* en ruta inexistente `/admin/debug` (`401`).

   ![CP-SEG-08 Ruta denyAll](capturas/08-bruno-cp-seg-08-ruta-denyall.png)

---

### 4.3 Suite automatizada de seguridad (JUnit 5 + Testcontainers) · **68 / 68 Pasó**

Para verificar los escenarios autenticados y de frontera que no se prueban sin credenciales en producción (RBAC, vinculación y baja de repartidor con PostgreSQL real, validación de claims JWT, tokens de servicio y límite de tamaño de solicitud `413`), se ejecutó la batería de pruebas de seguridad JUnit 5 de los tres microservicios Java:

```powershell
# API Gateway
.\mvnw.cmd test "-Dtest=AccesoMetricasTests,DescubrimientoJwtTests,ValidadorTokenDespachoTests,FiltroCabeceraInternaTests,FiltroTamanoSolicitudTests,ArranqueSeguridadGatewayTests,IntegracionSeguridadApimGatewayTests"

# Servicio Gestión de Despachos
.\mvnw.cmd test "-Dtest=AccesoMetricasTests,DescubrimientoJwtTests,FiltroAccesoInternoTests,ValidadorTokenDespachoTests,ProveedorTokenServicioTests,IntegracionSeguridadApimGestionTests"

# Servicio Operación de Reparto (con Testcontainers PostgreSQL/PostGIS en Docker)
.\mvnw.cmd test "-Dpruebas.postgres.externo=false" "-Dtest=AccesoMetricasTests,FiltroAccesoInternoTests,ValidadorTokenDespachoTests,IntegracionJwtSeguridadTests,IntegracionSeguridadApimOperacionTests,AccesoPerfilRepartidorHttpTests"
```

| Servicio | Nivel | Clases ejecutadas | Resultado | Controles verificados | Log |
|---|---|---|---|---|---|
| **`api-gateway`** | Unitaria + Integración | 7 clases (`ArranqueSeguridadGatewayTests`, `IntegracionSeguridadApimGatewayTests`, `AccesoMetricasTests`, `DescubrimientoJwtTests`, `ValidadorTokenDespachoTests`, `FiltroCabeceraInternaTests`, `FiltroTamanoSolicitudTests`) | **23 / 23 Pasó** (`0` fallos) | Validación JWT RS256/JWKS (A07), Basic Auth métricas (A01/A02), inyección de cabecera interna (A01), rechazo `413 Content Too Large` en cuerpos excesivos o fragmentados (A02/A10) | [`junit-gateway.txt`](reportes/junit-gateway.txt) |
| **`servicio-gestion-despachos`** | Unitaria + Integración | 6 clases (`AccesoMetricasTests`, `DescubrimientoJwtTests`, `FiltroAccesoInternoTests`, `IntegracionSeguridadApimGestionTests`, `ProveedorTokenServicioTests`, `ValidadorTokenDespachoTests`) | **19 / 19 Pasó** (`0` fallos) | Enmascaramiento `404` sin filtrar la palabra `"gateway"` (A01/A10), tokens de servicio y humanos (A07) | [`junit-gestion.txt`](reportes/junit-gestion.txt) |
| **`servicio-operacion-reparto`** | Unitaria + Integración (BD real) | 6 clases (`AccesoPerfilRepartidorHttpTests`, `AccesoMetricasTests`, `FiltroAccesoInternoTests`, `IntegracionJwtSeguridadTests`, `IntegracionSeguridadApimOperacionTests`, `ValidadorTokenDespachoTests`) | **26 / 26 Pasó** (`0` fallos) | **RBAC real con PostgreSQL (Testcontainers):** repartidor sin vínculo `403`, vinculado `200`, tras baja `INACTIVO` bloqueado con `403` (A01); validación JWT RS256 (A07) | [`junit-operacion.txt`](reportes/junit-operacion.txt) |
| **Total Backend** | **19 clases** | — | **68 / 68 Pasó (100 %)** | **A01, A02, A07, A10** | — |

---

### 4.4 Desarrollo seguro en CI/CD (SAST, SCA, Secretos e Imágenes Docker)

Ambos repositorios integran compuertas bloqueantes de seguridad en GitHub Actions (`CI backend verde` y `CI frontend verde`). Se auditaron las ejecuciones vigentes en `main` (`CI/CD backend #205` commit `6f00cbf` y `CI/CD frontend` commit `9e8c30b`):

| Control | Herramienta | Backend (`6f00cbf`, 12 artefactos) | Frontend (`9e8c30b`, 8 artefactos) |
|---|---|---|---|
| **SAST (código propio)** | CodeQL (`security-extended`, bloquea $\ge 7$) | `java-kotlin`: **3 Medium** (`java/log-injection`), **0 bloqueantes** · `actions`: **0** | `javascript-typescript`: **0** · `actions`: **0** · Code scanning: **0 Open** |
| **SCA (dependencias)** | OWASP Dependency-Check `13.0.0` / `npm audit` + firmas | **0** CVEs con `CVSS >= 7` en los 3 servicios (`0` supresiones) | **0** vulnerabilidades `high/critical` en producción; firmas npm verificadas |
| **Secretos en historial** | Gitleaks `8.30.1` (verificado por SHA-256) | **0** secretos en todo el historial Git | **0** secretos en todo el historial Git |
| **Contenedores + SBOM** | Trivy `0.76.2` (verificado por SHA-256) + CycloneDX | **5 / 5** imágenes sin `CRITICAL/HIGH` corregibles + 5 SBOMs `.cdx.json` | *(No aplica: despliegue estático en Vercel)* |
| **Smoke test post-deploy** | GitHub Actions | `401` Gateway sin token, `404` Gestión directo, `404` Operación directo | Ambas SPAs responden `200` en Vercel tras `CI frontend verde` |

#### Remediaciones reales y clasificación de falsos positivos acreditadas en el proyecto

1. **SCA Backend (A03 — OWASP Dependency-Check):** detectó un CVE en `DOMPurify` embebido dentro de Swagger UI → se reemplazó Swagger UI por **Scalar** conservando los contratos OpenAPI JSON/YAML (`v0.3.0`, [`CHANGELOG.md`](../../../CHANGELOG.md)).
2. **SCA Frontend (A03 — `npm audit`):** detectó avisos de seguridad en React Router → se actualizó **React Router a `7.18.7`** en ambas aplicaciones (`G2-Despacho-Frontend`, PR #62, commit `07d5bf0`).
3. **SAST Frontend (A05/DoS — CodeQL):** detectó **`js/polynomial-redos`** en `cliente-api` → se corrigió eliminando la expresión regular vulnerable (`G2-Despacho-Frontend`, PR #60, commit `ae69f41`).
4. **Falso positivo SAST clasificado en Backend (CodeQL):** **`java/spring-disabled-csrf-protection` (severidad 8.8)** → excluido y justificado en [`.github/codeql/codeql-config.yml`](../../../.github/codeql/codeql-config.yml) porque la API es `STATELESS` con JWT en cabecera `Authorization`, sin cookies de sesión.
5. **Estabilización de CI/CD (*flaky build* en `imagenes`):** durante la auditoría se diagnosticó que el job `Imagen Docker` fallaba intermitentemente por rechazo de `repo.maven.apache.org` al `wget` de `./mvnw` desde ciertas IPs de runners. Se corrigió en el **PR #118** (commit `63a97c0` en `develop`) usando Maven preinstalado en la etapa descartable `compilacion` (`maven:3-eclipse-temurin-21`) sin alterar la imagen final de ejecución (`eclipse-temurin:21-jre-jammy`) y agregando reintentos a `docker build` y a las descargas `curl` verificadas por SHA-256.

#### Capturas CI/CD y CodeQL (Backend y Frontend)

9. Pipeline `CI/CD backend #205` en verde (`6f00cbf`).

   ![CI Backend en verde](capturas/09-ci-backend-verde.png)

10. Resumen Backend: OWASP Dependency-Check (`0` CVEs $\ge 7$), Gitleaks (`0` secretos) y CodeQL `java-kotlin` (`0` bloqueantes).

    ![Resumen seguridad Backend](capturas/10-ci-backend-resumen-dependencias-secretos-codeql.png)

11. Artefactos de seguridad del Backend conservados con digest SHA-256 (12 artefactos).

    ![Artefactos Backend](capturas/11-ci-backend-artefactos.jpg)

12. Resumen CodeQL (`java-kotlin` y `actions`) y Trivy + SBOM CycloneDX (`api-gateway` y `servicio-gestion-despachos`).

    ![CodeQL y Trivy parte 1](capturas/12-ci-backend-codeql-trivy-1.png)

13. Resumen Trivy + SBOM CycloneDX (`servicio-operacion-reparto`, `seguridad-local` y `ventas-local`).

    ![Trivy parte 2](capturas/13-ci-backend-trivy-2.png)

14. Verificación post-despliegue en Render: commit `6f00cbf` activo y smoke test de seguridad (`401`, `404`, `404`).

    ![Smoke test producción Backend](capturas/14-ci-backend-smoke-produccion.png)

15. GitHub *Security and quality → Code scanning* (Backend): 3 alertas Medium (`java/log-injection`), 0 críticas/altas.

    ![Code scanning Backend](capturas/15-codeql-backend-code-scanning.png)

16. Detalle de la alerta Medium `#3` (`java/log-injection` en `RespuestasSeguridad.java:64`).

    ![Detalle Log Injection Backend](capturas/16-codeql-backend-log-injection-detalle.png)

17. Pipeline `CI/CD frontend` en verde tras el PR de cabeceras OWASP (`9e8c30b`).

    ![CI Frontend en verde](capturas/17-ci-frontend-verde.png)

18. Resumen Frontend: `npm audit` (`0` high/critical), Gitleaks (`0` secretos), CodeQL (`0` hallazgos) y producción Vercel (`200`).

    ![Resumen seguridad Frontend](capturas/18-ci-frontend-resumen-seguridad.png)

19. Artefactos de seguridad del Frontend conservados con digest SHA-256 (8 artefactos).

    ![Artefactos Frontend](capturas/19-ci-frontend-artefactos.png)

20. GitHub *Security and quality → Code scanning* (Frontend): `0 Open`.

    ![Code scanning Frontend](capturas/20-codeql-frontend-code-scanning.png)

---

## 5. Hallazgos y defectos por severidad y estado

| Severidad | Detectados en auditoría / ciclo | Corregidos / Mitigados | Falsos positivos justificados | Riesgos residuales abiertos |
|---|---|---|---|---|
| **Crítica** | 0 | 0 | 0 | **0** |
| **Alta** | 4 *(DOMPurify SCA, React Router SCA, ReDoS SAST, CSRF SAST)* | 3 | 1 *(CSRF en API stateless)* | **0** |
| **Media** | 11 *(4 ZAP × 2 apps + 3 CodeQL Log Injection)* | 4 *(CSP ausente y Anti-clickjacking en ambas apps)* | 2 *(CORS `*` en assets públicos de Vercel × 2 apps)* | **5** *(3 `java/log-injection` en Backend; 2 ZAP residuales en SPA: `style-src unsafe-inline` y SRI Google Fonts)* |
| **Baja** | 8 *(4 ZAP × 2 apps)* | 6 *(`nosniff`, `Permissions-Policy` y `COOP` en ambas apps)* | 0 | **2** *(`COEP` en ambas apps por compatibilidad con OpenStreetMap)* |

---

## 6. Cobertura y métricas de seguridad

| Indicador QA | Valor obtenido | Meta / Umbral | Cumplimiento |
|---|---|---|---|
| Vulnerabilidades Críticas o Altas abiertas (SAST + SCA + Trivy + DAST) | **0** | `0` | Cumple |
| Casos dinámicos de seguridad API aprobados (Bruno) | **100 % (8 / 8)** | $\ge 100\,\%$ | Cumple |
| Pruebas automatizadas de seguridad aprobadas (JUnit 5) | **100 % (68 / 68)** | $\ge 100\,\%$ | Cumple |
| Reducción de alertas Low en DAST ZAP Frontend | **−75 % (4 → 1 por app)** | Reducción verificada | Cumple |
| Secretos expuestos en el historial Git (Backend y Frontend) | **0** | `0` | Cumple |
| Cobertura OWASP Top 10:2025 evidenciada | **7 categorías** | $\ge 2$ categorías | Supera |

---

## 7. Riesgos residuales y recomendaciones

| # | Riesgo residual | Severidad | OWASP 2025 | Justificación técnica y recomendación |
|---|---|---|---|---|
| 1 | **`java/log-injection` (3 alertas CodeQL en Gestión)** en `RespuestasSeguridad.java:39,64` y `ManejadorErroresApi.java:33` | Media | A09 / A05 | Registran `solicitud.getRequestURI()` sin limpiar `\r`/`\n`. **Recomendación:** sanitizar caracteres de control (`replaceAll("[\r\n]", "_")`) en el próximo parche menor de `servicio-gestion-despachos` para llevar Code scanning a `0 Open`. |
| 2 | **`CSP: style-src unsafe-inline`** (ZAP en ambas SPAs) | Media | A02 / A05 | Mantine UI y Leaflet inyectan estilos inline en tiempo de ejecución; en una SPA estática sin SSR no existen *nonces* por petición. `script-src 'self'` ya bloquea ejecución de JavaScript inyectado. **Recomendación:** mantener `'self'` estricto en `script-src` y evaluar *nonces* solo si se adopta renderizado en servidor. |
| 3 | **SRI ausente en Google Fonts** (ZAP `90003`) | Media | A08 | Google Fonts genera CSS dinámico distinto por navegador y no soporta hash SRI fijo. Mitigado parcialmente con `style-src`/`font-src` restringidos. **Recomendación:** autoalojar las tipografías (`@fontsource`) en una mejora posterior. |
| 4 | **CORS `*` en assets estáticos de Vercel** (ZAP `10098`) | Media (FP/Bajo) | A02 | Solo aplica a archivos públicos de la SPA (`.js`, `.css`, `index.html`). No expone sesiones ni datos de negocio (el API Gateway mantiene lista blanca CORS estricta verificada en `CP-SEG-06`). |
| 5 | **Ausencia de `COEP`** (ZAP `90004`) | Baja | A02 | Activar `Cross-Origin-Embedder-Policy: require-corp` impediría cargar los tiles públicos de OpenStreetMap (F-01), que no envían cabecera `CORP`. |
| 6 | ***Rate limiting* y protección perimetral (APIM)** | Media (Evolutivo) | A01 / A06 | Propuesto documentalmente en `G2-Despacho-Specs/arquitectura/api-management-gateway.md` para limitar ráfagas y fuerza bruta en el borde del Gateway. |

---

## 8. Conclusiones y recomendación Go / No-Go

### Conclusiones
1. El módulo de Despacho combina **desarrollo seguro automatizado (Shift Left)** en ambos pipelines CI/CD con **verificación dinámica en producción** (DAST + pruebas de caja negra + pruebas automatizadas JUnit 5), acreditando protección real sobre **7 categorías del OWASP Top 10:2025**.
2. La auditoría DAST con OWASP ZAP permitió detectar y cerrar **5 alertas accionables de configuración por cada aplicación frontend** (*Antes vs. Después*), activando `Content-Security-Policy` (`script-src 'self'`), protección anti-clickjacking (`X-Frame-Options: DENY` + `frame-ancestors 'none'`), `nosniff`, `Permissions-Policy` y `COOP`.
3. Las pruebas de caja negra en Bruno (**8/8**) y la suite JUnit 5 (**68/68**) confirmaron que el backend rechaza peticiones sin autenticación (`401`), tokens JWT falsificados con `alg: none` (`401`), bypass directo a microservicios (`404`), accesos sin vínculo o tras baja de repartidor (`403`), orígenes CORS no autorizados (`403`), payloads de inyección (`401` genérico) y cuerpos sobredimensionados (`413`), sin exponer *stack traces*.
4. La auditoría de Code scanning permitió detectar proactivamente 3 alertas medias de `java/log-injection` en Gestión, documentadas con plan de remediación concreto, y estabilizar el pipeline Docker (`PR #118`).

### Veredicto QA: **GO (Aprobado para Hito 6)**
Se cumplen todos los criterios de salida definidos: **`0` hallazgos críticos o altos abiertos**, **100 %** de pruebas dinámicas y automatizadas de seguridad aprobadas, compuertas `CI backend verde` y `CI frontend verde` en producción y riesgos residuales medios/bajos debidamente clasificados y justificados.
