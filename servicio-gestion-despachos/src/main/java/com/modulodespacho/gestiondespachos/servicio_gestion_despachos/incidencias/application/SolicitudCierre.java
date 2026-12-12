package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(
        name = "SolicitudCierreDespacho",
        additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
public record SolicitudCierre(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1) String idIncidencia,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") int versionDespacho,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 500)
                String motivo,
        @Schema(maxLength = 500, nullable = true) String observacion) {}
