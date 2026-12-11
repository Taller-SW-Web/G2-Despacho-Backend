package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(
        name = "SolicitudReprogramacion",
        additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record SolicitudReprogramacion(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1) String idIncidencia,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") int versionDespacho,
        @Schema(
                        requiredMode = Schema.RequiredMode.REQUIRED,
                        description = "Fecha civil futura en America/Lima")
                LocalDate nuevaFechaProgramada,
        @Schema(maxLength = 500, nullable = true) String observacion) {}
