# PERF-05 · Persona A

Fecha local: 20261127-204319. Ver tiempos UTC en JTL/ventanas.
Commit medido: `4a81f6ddaef557937c4cbce545059a761a040606`.
Entorno, preparación, comandos y límites: CIERRE-HITO5.md y fuentes-medidas/pruebas/.

| Fase | Muestras | Duración s | Tasa objetivo / lograda | p50 / p95 / p99 ms | Errores % | Resultado |
|---|---|---|---|---|---|---|
| RUTA-CARGA | 899 | 300 | 3.0 / 2.997 | 11 / 13 / 18 | 0.0 | Aprobado |

CPU/RAM: recursos.csv y recursos-resumen.json (incluyen setup y calentamiento).
Validaciones de negocio: sin fallos en las respuestas exitosas; ver resumen.json.
B añade reconciliacion.json; PERF-03 añade conteos.json.
Evidencia: JTL, html/index.html, grafica.png, ventanas.json, jars.sha256, commit.txt y commit-final.txt.
Resultado: **Aprobado**. No acredita proveedores externos ni revisión humana.
