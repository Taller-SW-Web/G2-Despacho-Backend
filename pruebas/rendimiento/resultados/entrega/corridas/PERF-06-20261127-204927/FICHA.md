# PERF-06 · Persona A

Fecha local: 20261127-204927. Ver tiempos UTC en JTL/ventanas.
Commit medido: `4a81f6ddaef557937c4cbce545059a761a040606`.
Entorno, preparación, comandos y límites: CIERRE-HITO5.md y fuentes-medidas/pruebas/.

| Fase | Muestras | Duración s | Tasa objetivo / lograda | p50 / p95 / p99 ms | Errores % | Resultado |
|---|---|---|---|---|---|---|
| RUTA-BASE | 360 | 120 | 3.0 / 3.0 | 8 / 11 / 12 | 0.0 | Aprobado |
| RUTA-PICO | 300 | 30 | 10.0 / 10.0 | 6 / 8 / 9 | 0.0 | Aprobado |
| RUTA-RECUPERACION | 179 | 60 | 3.0 / 2.983 | 8 / 10 / 11 | 0.0 | Aprobado |
| RUTA-RECUPERACION@ultimos30 | 89 | 30 | 3.0 / 2.967 | 9 / 10 / 11 | 0.0 | Aprobado |

CPU/RAM: recursos.csv y recursos-resumen.json (incluyen setup y calentamiento).
Validaciones de negocio: sin fallos en las respuestas exitosas; ver resumen.json.
B añade reconciliacion.json; PERF-03 añade conteos.json.
Evidencia: JTL, html/index.html, grafica.png, ventanas.json, jars.sha256, commit.txt y commit-final.txt.
Resultado: **Aprobado**. No acredita proveedores externos ni revisión humana.
