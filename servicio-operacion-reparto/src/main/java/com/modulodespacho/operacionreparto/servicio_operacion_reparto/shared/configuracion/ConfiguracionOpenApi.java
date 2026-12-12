package com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.configuracion;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.filters.OpenApiMethodFilter;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;

@Configuration
public class ConfiguracionOpenApi {

    @Bean
    OpenAPI documentacion(@Value("${despacho.gateway.url-publica}") String urlGateway) {
        return new OpenAPI()
                .info(
                        new Info()
                                .title("Operación de Reparto")
                                .version("v1")
                                .description(
                                        "API de F-03, F-05, F-06 y capacidades transversales. Las operaciones públicas se ejecutan por el Gateway. "
                                                + "[Contrato canónico](https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/api-contract-operacion-reparto.md). "
                                                + "La autenticación pertenece a Seguridad; el estado canónico y las transiciones pertenecen a Gestión. "
                                                + "Las APIs consumidas se enlazan a sus proveedores y no se presentan como rutas propias."))
                .addServersItem(
                        new Server().url(urlGateway).description("Entrada pública del API Gateway"))
                .components(
                        new Components()
                                .addSecuritySchemes(
                                        "bearerAuth",
                                        new SecurityScheme()
                                                .type(SecurityScheme.Type.HTTP)
                                                .scheme("bearer")
                                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    @Bean
    GroupedOpenApi administracion() {
        return GroupedOpenApi.builder()
                .group("administracion")
                .displayName("Operación · Administración")
                .pathsToMatch(
                        "/api/v1/repartidores/**",
                        "/api/v1/furgonetas/**",
                        "/api/v1/jornadas/**",
                        "/api/v1/flota/**",
                        "/api/v1/evidencias/**")
                .build();
    }

    @Bean
    GroupedOpenApi repartidor() {
        return GroupedOpenApi.builder()
                .group("repartidor")
                .displayName("Operación · Repartidor y evidencias")
                .pathsToMatch("/api/v1/repartidor/**", "/api/v1/evidencias/**")
                .build();
    }

    @Bean
    OpenApiCustomizer excluirRutasInternasDelDocumentoGeneral() {
        return api -> {
            if (api.getPaths() != null)
                api.getPaths().keySet().removeIf(ruta -> !ruta.startsWith("/api/v1/"));
        };
    }

    @Bean
    OpenApiMethodFilter excluirEsquemasInternosDelDocumentoGeneral() {
        return metodo -> {
            RequestMapping mapping =
                    AnnotatedElementUtils.findMergedAnnotation(metodo, RequestMapping.class);
            return mapping == null
                    || java.util.Arrays.stream(mapping.path())
                            .noneMatch(ruta -> ruta.startsWith("/internal/"));
        };
    }

    @Bean
    @ConditionalOnProperty(name = "despacho.documentacion.interna-habilitada", havingValue = "true")
    GroupedOpenApi interna(
            @Value("${despacho.documentacion.url-interna:http://localhost:8082}") String servidor) {
        return GroupedOpenApi.builder()
                .group("interna")
                .displayName("Operación · API interna")
                .pathsToMatch("/internal/v1/**")
                .addOpenApiCustomizer(
                        api ->
                                api.setServers(
                                        List.of(
                                                new Server()
                                                        .url(servidor)
                                                        .description(
                                                                "Servicio de Operación en la red interna"))))
                .build();
    }
}
