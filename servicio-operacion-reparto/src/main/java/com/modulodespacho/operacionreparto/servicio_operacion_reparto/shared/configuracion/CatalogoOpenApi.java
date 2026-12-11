package com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.configuracion;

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

/** Catálogo por operación: el cierre y el contexto de una jornada tienen funcionalidades distintas. */
@Configuration
public class CatalogoOpenApi {
    private static final String CONTRATO =
            "https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/api-contract-operacion-reparto.md";

    @Bean
    GlobalOpenApiCustomizer catalogarOperacion() {
        return api -> {
            if (api.getPaths() == null) return;
            api.getComponents()
                    .addSchemas(
                            "ProblemaDespacho",
                            new ObjectSchema()
                                    .addProperty("type", new StringSchema().format("uri"))
                                    .addProperty("title", new StringSchema())
                                    .addProperty("status", new IntegerSchema())
                                    .addProperty("code", new StringSchema())
                                    .addProperty("detail", new StringSchema())
                                    .addProperty("instance", new StringSchema())
                                    .addProperty("correlationId", new StringSchema())
                                    .addProperty(
                                            "timestamp", new StringSchema().format("date-time"))
                                    .addProperty(
                                            "errores",
                                            new ArraySchema()
                                                    .items(
                                                            new ObjectSchema()
                                                                    .addProperty(
                                                                            "campo",
                                                                            new StringSchema())
                                                                    .addProperty(
                                                                            "motivo",
                                                                            new StringSchema()))));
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
        operacion.setTags(List.of("Operación · " + ficha.etiqueta()));
        operacion.setExternalDocs(
                new ExternalDocumentation()
                        .description("Contrato canónico y reglas de la operación")
                        .url(CONTRATO + ficha.ancla()));
        String descripcion = operacion.getDescription();
        operacion.setDescription(
                (descripcion == null ? "" : descripcion + "\n\n")
                        + "**Autorización:** "
                        + ficha.autorizacion());
        if (operacion.getSummary() == null) operacion.setSummary(metodo + " · " + ficha.etiqueta());
        operacion.addExtension("x-servicio-proveedor", "servicio-operacion-reparto");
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
                        "403", error("Identidad válida sin autorización o perfil requerido"));
        operacion
                .getResponses()
                .addApiResponse("400", error("Formato, campos, parámetros o cabeceras inválidos"));
        if (ruta.contains("{"))
            operacion
                    .getResponses()
                    .addApiResponse("404", error("Recurso inexistente o ajeno al consumidor"));
        if (!metodo.name().equals("GET"))
            operacion
                    .getResponses()
                    .addApiResponse(
                            "409",
                            error("Estado, versión, idempotencia o referencia incompatible"));
        operacion
                .getResponses()
                .addApiResponse(
                        "503",
                        error("Dependencia o consulta necesaria temporalmente no disponible"));
        if (ruta.equals("/internal/v1/capacidad/reservas") || ruta.endsWith("/transferencias"))
            operacion
                    .getResponses()
                    .addApiResponse("422", error("La carga supera la capacidad admitida"));
        if (operacion.getParameters() != null)
            operacion
                    .getParameters()
                    .forEach(
                            parametro -> {
                                if ("Idempotency-Key".equals(parametro.getName())) {
                                    parametro.setRequired(true);
                                    parametro.setDescription(
                                            "UUID v4. Repetir con el mismo ejecutor, clave y contenido recupera el resultado sin duplicar el efecto.");
                                    parametro.setSchema(
                                            new StringSchema()
                                                    .format("uuid")
                                                    .pattern(
                                                            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"));
                                }
                            });
        if (ruta.endsWith("/inicio-traslado")
                || (ruta.startsWith("/api/v1/jornadas/") && ruta.endsWith("/cierre")))
            operacion.setRequestBody(null);
        if (metodo.name().equals("POST")
                && (ruta.equals("/api/v1/repartidores")
                        || ruta.equals("/api/v1/furgonetas")
                        || ruta.equals("/api/v1/jornadas"))) {
            ApiResponse respuesta = operacion.getResponses().remove("200");
            if (respuesta == null) respuesta = new ApiResponse();
            respuesta.setDescription("Recurso creado");
            respuesta.addHeaderObject(
                    "Location",
                    new Header().description("URI del recurso creado").schema(new StringSchema()));
            operacion.getResponses().addApiResponse("201", respuesta);
        }
        if ((ruta.startsWith("/api/v1/repartidores/")
                        && (metodo.name().equals("PATCH") || ruta.endsWith("/vinculacion")))
                || (ruta.startsWith("/api/v1/furgonetas/") && metodo.name().equals("PATCH"))
                || ruta.startsWith("/internal/v1/proyecciones/")) {
            operacion.getResponses().remove("200");
            operacion
                    .getResponses()
                    .addApiResponse(
                            "204", new ApiResponse().description("Operación aplicada; sin cuerpo"));
        }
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
        if (ruta.startsWith("/api/v1/repartidor/") || ruta.startsWith("/api/v1/evidencias/"))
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
        if (ruta.startsWith("/internal/")) {
            String etiqueta =
                    ruta.contains("proyecciones")
                            ? "Transversal · Interna · Proyecciones"
                            : ruta.contains("consulta-incidencias")
                                    ? "F-04 · Interna · Consulta de incidencias"
                                    : "F-06 · Interna · Reservas y transferencias";
            return new Ficha(
                    etiqueta,
                    "#5-api-interna-provista-por-operación",
                    "Token de servicio con sub=modulo-despacho y aud=api-despacho. No exige scopes internos.");
        }
        if (ruta.contains("evidencias"))
            return new Ficha(
                    "F-03 · Evidencias",
                    "#3-api-de-f-03-operación-del-repartidor",
                    ruta.endsWith("/acceso")
                            ? "JWT humano con rol GESTOR_DESPACHO o perfil local autorizado y propiedad del recurso."
                            : "JWT humano tipo=acceso con perfil local activo, vinculado al sub y propietario del recurso.");
        if (ruta.equals("/api/v1/repartidor/jornada"))
            return new Ficha(
                    "F-06 · Repartidor · Contexto de jornada",
                    "#42-jornadas-y-monitoreo",
                    perfil());
        if (ruta.startsWith("/api/v1/repartidor/"))
            return new Ficha(
                    "F-03 · Repartidor · Ruta y entregas",
                    "#3-api-de-f-03-operación-del-repartidor",
                    perfil());
        String etiqueta =
                ruta.startsWith("/api/v1/furgonetas")
                        ? "F-05 · Administración · Furgonetas"
                        : ruta.startsWith("/api/v1/repartidores") && !ruta.endsWith("/disponibles")
                                ? "F-05 · Administración · Repartidores"
                                : "F-06 · Administración · Jornadas y capacidad";
        return new Ficha(
                etiqueta,
                "#4-api-de-f-05-y-f-06-perfiles-flota-y-jornadas",
                "JWT humano tipo=acceso con rol GESTOR_DESPACHO.");
    }

    private String perfil() {
        return "JWT humano tipo=acceso. Requiere perfil local activo vinculado al sub y propiedad del recurso; no exige un rol global REPARTIDOR.";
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

    private record Ficha(String etiqueta, String ancla, String autorizacion) {}
}
