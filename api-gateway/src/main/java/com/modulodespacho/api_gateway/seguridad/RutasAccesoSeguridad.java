package com.modulodespacho.api_gateway.seguridad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Ruta común a los perfiles local/render, independiente de las listas de rutas de negocio. */
@Configuration
public class RutasAccesoSeguridad {
    @Bean
    RouteLocator rutasAccesoHumano(
            RouteLocatorBuilder constructor,
            @Value("${despacho.seguridad.url:${SEGURIDAD_URL:}}") String urlSeguridad,
            @Value("${despacho.seguridad.clave-apim:}") String claveApim) {
        var rutas = constructor.routes();
        // La demo sin autenticación puede arrancar sin proveedor de identidad configurado.
        // El modo normal sigue exigiendo SEGURIDAD_URL en ConfiguracionSeguridad.
        if (!urlSeguridad.isBlank()) {
            DestinoSeguridad destino = DestinoSeguridad.desde(urlSeguridad, claveApim);
            rutas.route(
                    "seguridad-acceso",
                    ruta ->
                            ruta.path(
                                            "/api/v1/auth/login",
                                            "/api/v1/auth/otp/solicitar",
                                            "/api/v1/auth/otp/verificar",
                                            "/api/v1/auth/refresh",
                                            "/api/v1/auth/logout",
                                            "/api/v1/auth/me")
                                    .or()
                                    .path(
                                            "/api/v1/password/politica",
                                            "/api/v1/password/recuperar",
                                            "/api/v1/password/cambiar")
                                    // Seguridad puede publicar el mismo CORS que ya añadió el
                                    // Gateway.
                                    // El Gateway ya valida CORS frente al navegador; quitar Origin
                                    // evita que el APIM de Seguridad corte el salto interno.
                                    .filters(
                                            filtros -> {
                                                filtros.removeRequestHeader("Origin");
                                                filtros.dedupeResponseHeader(
                                                        "Access-Control-Allow-Origin Access-Control-Allow-Credentials",
                                                        "RETAIN_UNIQUE");
                                                if (destino.requiereReescritura()) {
                                                    filtros.rewritePath(
                                                            "/api/v1/(?<resto>.*)",
                                                            destino.prefijoApi() + "/${resto}");
                                                }
                                                if (destino.tieneClaveApim()) {
                                                    filtros.setRequestHeader(
                                                            DestinoSeguridad.CABECERA_CLAVE_APIM,
                                                            destino.claveApim());
                                                } else {
                                                    filtros.removeRequestHeader(
                                                            DestinoSeguridad.CABECERA_CLAVE_APIM);
                                                }
                                                return filtros;
                                            })
                                    .uri(destino.origen()));
        }
        return rutas.build();
    }
}
