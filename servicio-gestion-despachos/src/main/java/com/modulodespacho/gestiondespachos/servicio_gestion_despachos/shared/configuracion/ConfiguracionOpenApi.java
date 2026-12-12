package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.configuracion;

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
                                .title("Gestión de Despachos")
                                .version("v1")
                                .description(
                                        "API de F-01, F-02, F-04 y capacidades transversales. Las operaciones públicas se ejecutan por el Gateway. "
                                                + "[Contratos canónicos](https://github.com/Taller-SW-Web/G2-Despacho-Specs/tree/main/integraciones). "
                                                + "Las APIs consumidas de Productos y Seguridad y el webhook saliente de Ventas pertenecen a sus proveedores; "
                                                + "[consultar integraciones](https://github.com/Taller-SW-Web/G2-Despacho-Specs/blob/main/integraciones/api-contract.md#4-matriz-de-comunicaciones-externas)."))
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
                .displayName("Gestión · Administración")
                .pathsToMatch("/api/v1/**")
                .pathsToExclude(
                        "/api/v1/cotizaciones", "/api/v1/seguimientos/**",
                        "/api/v1/despachos", "/api/v1/despachos/pedidos/**")
                .build();
    }

    @Bean
    GroupedOpenApi integraciones() {
        return GroupedOpenApi.builder()
                .group("integraciones")
                .displayName("Gestión · Integraciones externas")
                .pathsToMatch(
                        "/api/v1/cotizaciones", "/api/v1/seguimientos/**",
                        "/api/v1/despachos", "/api/v1/despachos/pedidos/**")
                .build();
    }

    /** El documento general también excluye operaciones privadas; no basta con ocultarlas en Scalar. */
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
            @Value("${despacho.documentacion.url-interna:http://localhost:8081}") String servidor) {
        return GroupedOpenApi.builder()
                .group("interna")
                .displayName("Gestión · API interna")
                .pathsToMatch("/internal/v1/**")
                .addOpenApiCustomizer(
                        api ->
                                api.setServers(
                                        List.of(
                                                new Server()
                                                        .url(servidor)
                                                        .description(
                                                                "Servicio de Gestión en la red interna"))))
                .build();
    }
}
