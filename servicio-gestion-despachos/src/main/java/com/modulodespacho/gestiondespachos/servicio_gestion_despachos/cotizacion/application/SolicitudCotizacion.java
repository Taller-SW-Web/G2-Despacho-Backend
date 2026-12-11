package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.cotizacion.application;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(
        description =
                "La cobertura se resuelve antes de validar líneas o consultar Productos. Omitir líneas consulta solo cobertura; no se crea un despacho.",
        example =
                "{\"destino\":{\"distrito\":\"San Borja\"},\"lineas\":[{\"sku\":\"SKU-DEMO-01\",\"cantidad\":1}]}")
public record SolicitudCotizacion(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Destino destino,
        @ArraySchema(
                        minItems = 1,
                        arraySchema =
                                @Schema(
                                        nullable = true,
                                        description =
                                                "Opcional. Hasta 100 SKU únicos después de agrupar; una lista vacía se rechaza al validar las líneas"))
                List<Linea> lineas) {
    @Schema(name = "DestinoCotizacion")
    public record Destino(
            String direccion,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1) String distrito,
            String codigoPostal) {}

    @Schema(name = "LineaCotizacion")
    public record Linea(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1) String sku,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") Integer cantidad) {}
}
