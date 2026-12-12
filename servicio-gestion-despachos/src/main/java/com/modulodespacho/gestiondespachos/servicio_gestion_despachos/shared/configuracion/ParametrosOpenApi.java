package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.configuracion;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.Parameter;
import java.math.BigDecimal;
import java.util.List;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** MultiValueMap valida filtros estrictamente, pero necesita parámetros OpenAPI explícitos. */
@Configuration
public class ParametrosOpenApi {
    @Bean
    GlobalOpenApiCustomizer documentarParametros() {
        return api -> {
            if (api.getPaths() == null) return;
            api.getPaths()
                    .forEach(
                            (ruta, recurso) -> {
                                recurso.readOperations()
                                        .forEach(
                                                operacion -> {
                                                    if (operacion.getParameters() != null)
                                                        operacion
                                                                .getParameters()
                                                                .removeIf(
                                                                        parametro ->
                                                                                "parametros"
                                                                                        .equals(
                                                                                                parametro
                                                                                                        .getName()));
                                                });
                                Operation consulta = recurso.getGet();
                                if (consulta != null
                                        && (ruta.endsWith("/pendientes")
                                                || ruta.endsWith("/fallidos"))) {
                                    agregar(
                                            consulta,
                                            "pagina",
                                            new IntegerSchema().minimum(BigDecimal.ONE)._default(1),
                                            false);
                                    agregar(
                                            consulta,
                                            "tamanoPagina",
                                            new IntegerSchema()
                                                    .minimum(BigDecimal.ONE)
                                                    .maximum(BigDecimal.valueOf(100))
                                                    ._default(20),
                                            false);
                                    agregar(
                                            consulta,
                                            "fechaDesde",
                                            new StringSchema().format("date"),
                                            false);
                                    agregar(
                                            consulta,
                                            "fechaHasta",
                                            new StringSchema().format("date"),
                                            false);
                                    if (ruta.endsWith("/pendientes")) {
                                        agregar(consulta, "idZona", new StringSchema(), false);
                                        agregar(
                                                consulta,
                                                "tipoIntento",
                                                new StringSchema()
                                                        ._enum(
                                                                List.of(
                                                                        "TODOS",
                                                                        "PRIMER_INTENTO",
                                                                        "REINTENTOS"))
                                                        ._default("TODOS"),
                                                false);
                                    } else {
                                        agregar(
                                                consulta,
                                                "motivo",
                                                new StringSchema().minLength(1),
                                                false);
                                        agregar(
                                                consulta,
                                                "recepcion",
                                                new StringSchema()
                                                        ._enum(
                                                                List.of(
                                                                        "TODOS",
                                                                        "PENDIENTE_RETORNO",
                                                                        "RECIBIDO_EN_CENTRO"))
                                                        ._default("TODOS"),
                                                false);
                                        agregar(
                                                consulta,
                                                "soloRetornosAtrasados",
                                                new BooleanSchema()._default(false),
                                                false);
                                    }
                                }
                                if (consulta != null
                                        && (ruta.equals("/api/v1/distritos")
                                                || ruta.equals("/api/v1/distritos/geometrias"))) {
                                    agregar(consulta, "nombre", new StringSchema(), false);
                                    agregar(
                                            consulta,
                                            "estado",
                                            new StringSchema()
                                                    ._enum(List.of("ACTIVO", "INACTIVO", "TODOS"))
                                                    ._default(
                                                            ruta.endsWith("/geometrias")
                                                                    ? "TODOS"
                                                                    : "ACTIVO"),
                                            false);
                                }
                                if (ruta.equals("/api/v1/distritos/{id}")
                                        && recurso.getDelete() != null)
                                    agregar(
                                            recurso.getDelete(),
                                            "versionDistrito",
                                            new IntegerSchema()
                                                    .format("int64")
                                                    .minimum(BigDecimal.ZERO),
                                            true);
                            });
        };
    }

    private void agregar(
            Operation operacion, String nombre, Schema<?> esquema, boolean obligatorio) {
        operacion.addParametersItem(
                new Parameter()
                        .name(nombre)
                        .in("query")
                        .required(obligatorio)
                        .description("No admite valores vacíos ni parámetros repetidos")
                        .schema(esquema));
    }
}
