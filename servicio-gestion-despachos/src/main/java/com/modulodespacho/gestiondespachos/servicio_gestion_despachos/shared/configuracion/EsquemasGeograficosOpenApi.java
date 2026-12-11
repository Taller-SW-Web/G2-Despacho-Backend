package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.configuracion;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.math.BigDecimal;
import java.util.List;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Esquemas explícitos para los cuerpos JSON validados manualmente en distritos y geometrías. */
@Configuration
public class EsquemasGeograficosOpenApi {
    @Bean
    GlobalOpenApiCustomizer documentarGeografia() {
        return api -> {
            if (api.getPaths() == null) return;
            if (api.getPaths().keySet().stream()
                    .noneMatch(ruta -> ruta.startsWith("/api/v1/distritos"))) return;
            api.getComponents().addSchemas("NuevoDistrito", distrito(false));
            api.getComponents().addSchemas("EditarDistrito", distrito(true));
            api.getComponents()
                    .addSchemas(
                            "EstadoDistrito",
                            objeto("estado", "versionDistrito")
                                    .addProperty("estado", texto("ACTIVO", "INACTIVO"))
                                    .addProperty(
                                            "versionDistrito",
                                            new IntegerSchema()
                                                    .format("int64")
                                                    .minimum(BigDecimal.ZERO)));
            Schema<?> coordenada =
                    new ArraySchema()
                            .items(new NumberSchema())
                            .minItems(2)
                            .maxItems(2)
                            .description("[longitud, latitud], WGS84 / EPSG:4326");
            Schema<?> anillo = new ArraySchema().items(coordenada).minItems(4);
            Schema<?> poligono = new ArraySchema().items(anillo).minItems(1);
            Schema<?> geometria =
                    new Schema<>()
                            .oneOf(
                                    List.of(
                                            objeto("type", "coordinates")
                                                    .additionalProperties(true)
                                                    .addProperty("type", texto("Polygon"))
                                                    .addProperty("coordinates", poligono),
                                            objeto("type", "coordinates")
                                                    .additionalProperties(true)
                                                    .addProperty("type", texto("MultiPolygon"))
                                                    .addProperty(
                                                            "coordinates",
                                                            new ArraySchema()
                                                                    .items(poligono)
                                                                    .minItems(1))));
            api.getComponents().addSchemas("GeometriaGeoJson", geometria);
            Schema<?> entidad =
                    objeto("type", "properties", "geometry")
                            .additionalProperties(true)
                            .addProperty("type", texto("Feature"))
                            .addProperty(
                                    "properties",
                                    new ObjectSchema()
                                            .additionalProperties(true)
                                            .addProperty(
                                                    "ubigeo",
                                                    new StringSchema().pattern("^[0-9]{6}$"))
                                            .description(
                                                    "Ubigeo existente; si se omite, se requiere correspondencia explícita por índice"))
                            .addProperty("geometry", referencia("GeometriaGeoJson"));
            api.getComponents()
                    .addSchemas(
                            "ColeccionGeoJson",
                            objeto("type", "features")
                                    .additionalProperties(true)
                                    .addProperty("type", texto("FeatureCollection"))
                                    .addProperty(
                                            "features",
                                            new ArraySchema()
                                                    .items(entidad)
                                                    .minItems(1)
                                                    .maxItems(100)));
            api.getComponents()
                    .addSchemas(
                            "ColeccionGeoJsonVista",
                            objeto("type", "features")
                                    .addProperty("type", texto("FeatureCollection"))
                                    .addProperty(
                                            "features",
                                            new ArraySchema()
                                                    .items(
                                                            objeto("type", "properties", "geometry")
                                                                    .addProperty(
                                                                            "type",
                                                                            texto("Feature"))
                                                                    .addProperty(
                                                                            "properties",
                                                                            new ObjectSchema()
                                                                                    .additionalProperties(
                                                                                            true))
                                                                    .addProperty(
                                                                            "geometry",
                                                                            geometriaOpcional())))
                                    .addProperty(
                                            "zona",
                                            new ObjectSchema()
                                                    .addProperty(
                                                            "id", new StringSchema().format("uuid"))
                                                    .addProperty("nombre", new StringSchema())
                                                    .addProperty(
                                                            "estado",
                                                            texto("ACTIVO", "INACTIVO"))));
            api.getComponents()
                    .addSchemas(
                            "ValidarGeometrias",
                            objeto("geojson", "fuente", "versionFuente")
                                    .addProperty(
                                            "geojson",
                                            referencia("ColeccionGeoJson")
                                                    .description(
                                                            "De 1 a 100 entidades; anillos cerrados, válidos y dentro del ámbito administrado"))
                                    .addProperty(
                                            "fuente",
                                            new StringSchema().minLength(1).maxLength(200))
                                    .addProperty(
                                            "versionFuente",
                                            new StringSchema().minLength(1).maxLength(200))
                                    .addProperty(
                                            "nombreArchivo",
                                            new StringSchema()
                                                    .minLength(1)
                                                    .maxLength(255)
                                                    .description(
                                                            "Opcional; nombre sin rutas ni caracteres de control"))
                                    .addProperty(
                                            "correspondencias",
                                            new ArraySchema()
                                                    .maxItems(100)
                                                    .items(
                                                            objeto("indice", "ubigeo")
                                                                    .addProperty(
                                                                            "indice",
                                                                            new IntegerSchema()
                                                                                    .minimum(
                                                                                            BigDecimal
                                                                                                    .ZERO))
                                                                    .addProperty(
                                                                            "ubigeo",
                                                                            new StringSchema()
                                                                                    .pattern(
                                                                                            "^[0-9]{6}$")))));
            api.getComponents()
                    .addSchemas(
                            "ImportarGeometrias",
                            objeto("validacionId")
                                    .addProperty(
                                            "validacionId", new StringSchema().format("uuid")));
            api.getComponents()
                    .addSchemas(
                            "InformeGeometrias",
                            new ObjectSchema()
                                    .addProperty("valida", new BooleanSchema())
                                    .addProperty("validacionId", textoAnulable("uuid"))
                                    .addProperty("expiraEn", textoAnulable("date-time"))
                                    .addProperty("fuente", new StringSchema())
                                    .addProperty("versionFuente", new StringSchema())
                                    .addProperty("nombreArchivo", textoAnulable(null))
                                    .addProperty("entidades", new IntegerSchema())
                                    .addProperty("posiciones", new IntegerSchema())
                                    .addProperty(
                                            "errores",
                                            new ArraySchema()
                                                    .items(
                                                            objeto("campo", "motivo")
                                                                    .addProperty(
                                                                            "campo",
                                                                            new StringSchema())
                                                                    .addProperty(
                                                                            "motivo",
                                                                            new StringSchema())))
                                    .addProperty(
                                            "sugerencias",
                                            new ArraySchema()
                                                    .items(
                                                            new ObjectSchema()
                                                                    .addProperty(
                                                                            "indice",
                                                                            new IntegerSchema())
                                                                    .addProperty(
                                                                            "nombre",
                                                                            new StringSchema())
                                                                    .addProperty(
                                                                            "ubigeo",
                                                                            new StringSchema())))
                                    .addProperty(
                                            "distritos",
                                            new ArraySchema()
                                                    .items(
                                                            new ObjectSchema()
                                                                    .additionalProperties(true)))
                                    .addProperty("actuales", referencia("ColeccionGeoJsonVista"))
                                    .addProperty("propuesta", referencia("ColeccionGeoJsonVista")));
            api.getComponents()
                    .addSchemas(
                            "ResultadoImportacionGeometrias",
                            new ObjectSchema()
                                    .addProperty("importacionId", new StringSchema().format("uuid"))
                                    .addProperty("validacionId", new StringSchema().format("uuid"))
                                    .addProperty(
                                            "importadoEn", new StringSchema().format("date-time"))
                                    .addProperty("importadoPor", new StringSchema())
                                    .addProperty("fuente", new StringSchema())
                                    .addProperty("versionFuente", new StringSchema())
                                    .addProperty("nombreArchivo", textoAnulable(null))
                                    .addProperty(
                                            "distritos",
                                            new ArraySchema()
                                                    .items(
                                                            new ObjectSchema()
                                                                    .addProperty(
                                                                            "id",
                                                                            new StringSchema()
                                                                                    .format("uuid"))
                                                                    .addProperty(
                                                                            "ubigeo",
                                                                            new StringSchema())
                                                                    .addProperty(
                                                                            "versionGeometria",
                                                                            new IntegerSchema()
                                                                                    .format(
                                                                                            "int64")))));
            api.getPaths()
                    .forEach(
                            (ruta, recurso) -> {
                                if (ruta.equals("/api/v1/distritos") && recurso.getPost() != null)
                                    cuerpo(recurso.getPost(), "NuevoDistrito");
                                if (ruta.equals("/api/v1/distritos/{id}")
                                        && recurso.getPut() != null)
                                    cuerpo(recurso.getPut(), "EditarDistrito");
                                if (ruta.equals("/api/v1/distritos/{id}/estado")
                                        && recurso.getPatch() != null)
                                    cuerpo(recurso.getPatch(), "EstadoDistrito");
                                if (ruta.endsWith("geometrias/validaciones")
                                        && recurso.getPost() != null) {
                                    cuerpo(recurso.getPost(), "ValidarGeometrias");
                                    respuesta(
                                            recurso.getPost(),
                                            "application/json",
                                            "InformeGeometrias");
                                }
                                if (ruta.endsWith("geometrias/importaciones")
                                        && recurso.getPost() != null) {
                                    cuerpo(recurso.getPost(), "ImportarGeometrias");
                                    respuesta(
                                            recurso.getPost(),
                                            "application/json",
                                            "ResultadoImportacionGeometrias");
                                }
                                if (recurso.getGet() != null
                                        && (ruta.endsWith("/geometrias")
                                                || ruta.endsWith("/geometria")))
                                    respuesta(
                                            recurso.getGet(),
                                            "application/geo+json",
                                            "ColeccionGeoJsonVista");
                            });
        };
    }

    private Schema<?> geometriaOpcional() {
        return new Schema<>()
                .anyOf(
                        List.of(
                                referencia("GeometriaGeoJson"),
                                new Schema<>().types(java.util.Set.of("null"))));
    }

    private Schema<?> textoAnulable(String formato) {
        return new Schema<>().types(java.util.Set.of("string", "null")).format(formato);
    }

    private Schema<?> distrito(boolean edicion) {
        Schema<?> esquema =
                objeto("nombre", "provincia", "departamento", "ubigeo")
                        .addProperty("nombre", new StringSchema().minLength(1).maxLength(100))
                        .addProperty(
                                "provincia",
                                new StringSchema()
                                        .description(
                                                "Lima o Callao; coincide con departamento, sin distinguir mayúsculas"))
                        .addProperty(
                                "departamento",
                                new StringSchema()
                                        .description(
                                                "Lima o Callao; coincide con provincia, sin distinguir mayúsculas"))
                        .addProperty(
                                "ubigeo",
                                new StringSchema()
                                        .pattern("^(1501|0701)(0[1-9]|[1-9][0-9])$")
                                        .description(
                                                "Texto de seis dígitos; conservar ceros iniciales y el prefijo del ámbito elegido"));
        if (edicion) {
            esquema.addProperty(
                    "versionDistrito",
                    new IntegerSchema().format("int64").minimum(BigDecimal.ZERO));
            esquema.addRequiredItem("versionDistrito");
        }
        return esquema;
    }

    private Schema<?> objeto(String... obligatorios) {
        return new ObjectSchema().additionalProperties(false).required(List.of(obligatorios));
    }

    private StringSchema texto(String... opciones) {
        return (StringSchema) new StringSchema()._enum(List.of(opciones));
    }

    private Schema<?> referencia(String nombre) {
        return new Schema<>().$ref("#/components/schemas/" + nombre);
    }

    private void cuerpo(Operation operacion, String nombre) {
        operacion.setRequestBody(
                new RequestBody()
                        .required(true)
                        .content(
                                new Content()
                                        .addMediaType(
                                                "application/json",
                                                new MediaType().schema(referencia(nombre)))));
    }

    private void respuesta(Operation operacion, String tipo, String nombre) {
        operacion
                .getResponses()
                .addApiResponse(
                        "200",
                        new ApiResponse()
                                .description("Consulta o validación completada")
                                .content(
                                        new Content()
                                                .addMediaType(
                                                        tipo,
                                                        new MediaType()
                                                                .schema(referencia(nombre)))));
    }
}
