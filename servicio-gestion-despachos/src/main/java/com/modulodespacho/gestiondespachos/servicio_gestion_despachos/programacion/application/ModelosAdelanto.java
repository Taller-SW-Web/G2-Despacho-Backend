package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class ModelosAdelanto {
    private ModelosAdelanto() {}

    @io.swagger.v3.oas.annotations.media.Schema(
            name = "SolicitudAdelanto",
            additionalProperties =
                    io.swagger.v3.oas.annotations.media.Schema.AdditionalPropertiesValue.FALSE)
    public record Solicitud(
            @io.swagger.v3.oas.annotations.media.Schema(
                            requiredMode =
                                    io.swagger.v3.oas.annotations.media.Schema.RequiredMode
                                            .REQUIRED,
                            minLength = 1,
                            maxLength = 500)
                    String motivo) {}

    @io.swagger.v3.oas.annotations.media.Schema(name = "RespuestaAdelanto")
    public record Respuesta(
            UUID idDespacho,
            String estado,
            LocalDate fechaProgramadaAnterior,
            LocalDate fechaProgramada,
            int versionDespacho,
            String motivo,
            Instant actualizadoEn) {}
}
