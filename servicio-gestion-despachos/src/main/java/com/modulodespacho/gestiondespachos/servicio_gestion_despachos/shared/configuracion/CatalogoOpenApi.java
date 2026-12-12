package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.configuracion;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Clasifica el documento generado sin modificar el enrutamiento ni los permisos de negocio. */
@Configuration
public class CatalogoOpenApi {
    private static final String BASE =
            "https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/";
    private static final String GESTION = BASE + "api-contract-gestion-despachos.md";
    private static final String EXTERNO = BASE + "api-contract.md";

    @Bean
    GlobalOpenApiCustomizer catalogarGestion() {
        return api -> {
            if (api.getPaths() == null) return;
            api.getComponents().addSchemas("ProblemaDespacho", problema());
            api.getPaths()
                    .forEach(
                            (ruta, recurso) ->
                                    recurso.readOperationsMap()
                                            .forEach(
                                                    (metodo, operacion) ->
                                                            documentarOperacion(
                                                                    ruta, metodo, operacion)));
        };
    }

    private void documentarOperacion(String ruta, PathItem.HttpMethod metodo, Operation operacion) {
        Ficha ficha = clasificar(ruta);
        operacion.setTags(List.of("Gestión · " + ficha.etiqueta()));
        operacion.setExternalDocs(
                new ExternalDocumentation()
                        .description("Contrato canónico y reglas de la operación")
                        .url(ficha.contrato()));
        String descripcion = operacion.getDescription();
        operacion.setDescription(
                (descripcion == null ? "" : descripcion + "\n\n")
                        + "**Autorización:** "
                        + ficha.autorizacion());
        if (operacion.getSummary() == null) operacion.setSummary(metodo + " · " + ficha.etiqueta());
        operacion.addExtension("x-servicio-proveedor", "servicio-gestion-despachos");
        documentarErrores(operacion);
        if (!ruta.contains("catalogos"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "400",
                            error(
                                    "Formato, campos, parámetros o cabeceras inválidos; consultar errores por campo"));
        if (ruta.contains("{"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "404", error("Recurso inexistente o no accesible para el consumidor"));
        if (!metodo.name().equals("GET")
                && !ruta.equals("/api/v1/cotizaciones")
                && !ruta.endsWith("geometrias/validaciones"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "409", error("Estado, versión o clave de idempotencia incompatible"));
        operacion
                .getResponses()
                .addApiResponse(
                        "503",
                        error("Consulta o dependencia necesaria temporalmente no disponible"));
        if (ruta.equals("/api/v1/cotizaciones")
                || ruta.endsWith("/asignacion")
                || ruta.endsWith("/reasignacion")
                || ruta.equals("/api/v1/despachos"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "422",
                            error(
                                    "Regla de negocio impide procesar la solicitud; consultar el código canónico"));
        if (ruta.equals("/api/v1/cotizaciones")) {
            operacion
                    .getResponses()
                    .addApiResponse("429", error("Límite de cotizaciones excedido"));
            operacion
                    .getResponses()
                    .addApiResponse(
                            "502", error("Respuesta de Productos incompatible con su contrato"));
            operacion
                    .getResponses()
                    .addApiResponse(
                            "500",
                            error(
                                    "No se pudo persistir la cotización exacta; no devuelve un resultado parcial"));
        }
        if (operacion.getParameters() != null)
            operacion
                    .getParameters()
                    .forEach(
                            parametro -> {
                                if ("Idempotency-Key".equals(parametro.getName())) {
                                    parametro.setDescription(
                                            "UUID v4. Conservar la misma clave y contenido para recuperar el resultado original.");
                                    parametro.setSchema(
                                            new StringSchema()
                                                    .format("uuid")
                                                    .pattern(
                                                            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"));
                                    if (!ruta.startsWith("/api/v1/zonas"))
                                        parametro.setRequired(true);
                                }
                                if ("If-Match".equals(parametro.getName())) {
                                    parametro.setRequired(true);
                                    parametro.setDescription(
                                            ruta.endsWith("/secuencia")
                                                    ? "ETag fuerte de la ruta: 64 caracteres hexadecimales entre comillas."
                                                    : "Versión numérica del despacho entre comillas; no usar el ETag de la ruta.");
                                }
                            });
        if (ruta.equals("/api/v1/despachos") || ruta.endsWith("/simulaciones"))
            cambiarExito(operacion, "201", "Despacho creado", true);
        if (metodo.name().equals("POST")
                && (ruta.equals("/api/v1/zonas") || ruta.equals("/api/v1/distritos")))
            cambiarExito(operacion, "201", "Recurso creado", true);
        if (ruta.equals("/api/v1/despachos"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "200",
                            new ApiResponse()
                                    .description(
                                            "El pedido ya tiene un despacho; devuelve el existente")
                                    .content(operacion.getResponses().get("201").getContent()));
        if (ruta.endsWith("/recepcion-centro") || ruta.endsWith("/reenvio"))
            cambiarExito(
                    operacion,
                    "202",
                    "Solicitud aceptada; consultar el resultado de la sincronización",
                    false);
        if (ruta.endsWith("/cancelacion")) {
            ApiResponse respuesta = operacion.getResponses().get("200");
            operacion
                    .getResponses()
                    .addApiResponse(
                            "202",
                            new ApiResponse()
                                    .description(
                                            "Cancelación aceptada con sincronización pendiente")
                                    .content(respuesta == null ? null : respuesta.getContent()));
        }
        if (ruta.endsWith("/ruta") || ruta.endsWith("/secuencia"))
            operacion.getResponses().values().stream()
                    .filter(respuesta -> respuesta.getContent() != null)
                    .filter(respuesta -> respuesta.getContent().containsKey("application/json"))
                    .forEach(
                            respuesta ->
                                    respuesta.addHeaderObject(
                                            "ETag",
                                            new Header()
                                                    .description(
                                                            "Versión fuerte de la fotografía de ruta, incluidas las comillas")
                                                    .schema(new StringSchema())));
        if (ruta.startsWith("/api/v1/despachos")
                || ruta.startsWith("/api/v1/seguimientos")
                || ruta.startsWith("/api/v1/jornadas")
                || ruta.contains("catalogos"))
            operacion
                    .getResponses()
                    .forEach(
                            (codigo, respuesta) -> {
                                if (codigo.startsWith("2"))
                                    respuesta.addHeaderObject(
                                            "Cache-Control",
                                            new Header()
                                                    .schema(new StringSchema())
                                                    .example("no-store"));
                            });
    }

    private Ficha clasificar(String ruta) {
        if (ruta.startsWith("/internal/"))
            return new Ficha(
                    "Transversal · Interna · Transiciones y motivos",
                    GESTION + "#6-api-interna-provista-por-gestión",
                    "Token de servicio con sub=modulo-despacho y aud=api-despacho. No exige scopes internos.");
        if (ruta.equals("/api/v1/cotizaciones"))
            return new Ficha(
                    "F-01 · Integración · Cotización",
                    EXTERNO + "#51-solicitar-cotización",
                    "Token tipo=servicio, aud=api-despacho y scope cotizaciones:calcular.");
        if (ruta.startsWith("/api/v1/seguimientos/"))
            return new Ficha(
                    "RT-04 · Integración · Seguimiento",
                    EXTERNO + "#61-consultar-por-identificador-de-pedido",
                    "Token tipo=servicio, aud=api-despacho y scope seguimientos:leer.");
        if (ruta.equals("/api/v1/despachos") || ruta.startsWith("/api/v1/despachos/pedidos/"))
            return new Ficha(
                    "F-02 · Integración · Ventas",
                    EXTERNO + "#7-f-02-integración-con-ventas-y-postventa",
                    "Token tipo=servicio de modulo-ventas, aud=api-despacho y scope "
                            + (ruta.equals("/api/v1/despachos")
                                    ? "despachos:crear."
                                    : "despachos:cancelar."));
        String etiqueta;
        String ancla;
        if (ruta.contains("geometria")) {
            etiqueta = "F-01 · Administración · Geometrías";
            ancla = "#312-geometrías-y-mapas-administrativos--14112026";
        } else if (ruta.startsWith("/api/v1/distritos")) {
            etiqueta = "F-01 · Administración · Distritos";
            ancla = "#311-administración-de-distritos--13112026";
        } else if (ruta.startsWith("/api/v1/zonas")) {
            etiqueta = "F-01 · Administración · Zonas y tarifas";
            ancla = "#31-zonas-y-tarifas";
        } else if (ruta.contains("eventos-ventas")) {
            etiqueta = "RT-03 · Administración · Eventos de Ventas";
            ancla = "#53-consultar-el-detalle-de-una-incidencia--es-f04-02";
        } else if (ruta.contains("catalogos")) {
            etiqueta = "Transversal · Catálogo de motivos";
            ancla = "#4-catálogo-único-de-motivos-de-fallo";
        } else if (ruta.endsWith("/fallidos")
                || ruta.endsWith("/incidencia")
                || ruta.endsWith("/recepcion-centro")
                || ruta.endsWith("/reprogramacion")
                || ruta.endsWith("/cierre")) {
            etiqueta = "F-04 · Administración · Entregas fallidas";
            ancla = "#5-api-de-f-04-entregas-fallidas";
        } else {
            etiqueta = "F-02 · Administración · Programación y asignación";
            ancla = "#32-programación-y-asignación";
        }
        return new Ficha(
                etiqueta,
                GESTION + ancla,
                "JWT humano tipo=acceso con rol GESTOR_DESPACHO."
                        + (ruta.contains("catalogos")
                                ? " Diferencia pendiente: el contrato también contempla perfil local autorizado; la implementación de Gestión exige gestor. El repartidor consulta su adaptador de Operación."
                                : ""));
    }

    private void documentarErrores(Operation operacion) {
        operacion
                .getResponses()
                .addApiResponse(
                        "401",
                        error("Token ausente, inválido o vencido")
                                .addHeaderObject(
                                        "WWW-Authenticate",
                                        new Header().schema(new StringSchema()).example("Bearer")));
        operacion
                .getResponses()
                .addApiResponse(
                        "403", error("Identidad válida sin el permiso o la propiedad requeridos"));
        operacion
                .getResponses()
                .values()
                .forEach(
                        respuesta ->
                                respuesta.addHeaderObject(
                                        "X-Correlation-Id",
                                        new Header()
                                                .description("Identificador de trazabilidad")
                                                .schema(new StringSchema())));
    }

    private ApiResponse error(String descripcion) {
        return new ApiResponse()
                .description(descripcion)
                .content(
                        new Content()
                                .addMediaType(
                                        "application/problem+json",
                                        new MediaType()
                                                .schema(
                                                        new Schema<>()
                                                                .$ref(
                                                                        "#/components/schemas/ProblemaDespacho"))));
    }

    private Schema<?> problema() {
        return new ObjectSchema()
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("code", new StringSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema())
                .addProperty("correlationId", new StringSchema())
                .addProperty("timestamp", new StringSchema().format("date-time"))
                .addProperty(
                        "errores",
                        new ArraySchema()
                                .items(
                                        new ObjectSchema()
                                                .addProperty("campo", new StringSchema())
                                                .addProperty("motivo", new StringSchema())))
                .addProperty(
                        "details",
                        new ObjectSchema()
                                .additionalProperties(true)
                                .description(
                                        "Extensiones específicas del error, por ejemplo skusAfectados"));
    }

    private void cambiarExito(
            Operation operacion, String codigo, String descripcion, boolean location) {
        ApiResponse respuesta = operacion.getResponses().remove("200");
        if (respuesta == null) respuesta = new ApiResponse();
        respuesta.setDescription(descripcion);
        if (location)
            respuesta.addHeaderObject(
                    "Location",
                    new Header()
                            .description(
                                    "URI del recurso creado. Para despachos, el detalle general conserva una diferencia contractual pendiente")
                            .schema(new StringSchema()));
        operacion.getResponses().addApiResponse(codigo, respuesta);
    }

    private record Ficha(String etiqueta, String contrato, String autorizacion) {}
}
