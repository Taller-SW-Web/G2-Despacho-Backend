package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "RecepcionCentro", additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record SolicitudRecepcion(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1) String idIncidencia,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") int versionDespacho,
        @Schema(
                        requiredMode = Schema.RequiredMode.REQUIRED,
                        description = "Debe seleccionarse explícitamente; false es válido")
                boolean selloIntacto,
        @Schema(maxLength = 500, nullable = true) String observacion) {}
