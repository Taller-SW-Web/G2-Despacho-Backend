package com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad;

import com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.errores.RespuestasSeguridad;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

@Configuration
@EnableMethodSecurity
public class ConfiguracionSeguridad {

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name = "despacho.demo.sin-autenticacion",
            havingValue = "false",
            matchIfMissing = true)
    JwtDecoder decodificadorJwt(
            @Value("${despacho.seguridad.url}") String urlSeguridad,
            @Value("${despacho.seguridad.audiencia}") String audiencia,
            @Value("${despacho.seguridad.algoritmo}") String algoritmo) {
        Assert.hasText(
                urlSeguridad, "Configure SEGURIDAD_URL con el origen del servicio de Seguridad");
        URI origen = URI.create(urlSeguridad);
        Assert.isTrue(
                ("http".equalsIgnoreCase(origen.getScheme())
                                || "https".equalsIgnoreCase(origen.getScheme()))
                        && origen.getHost() != null
                        && origen.getRawUserInfo() == null
                        && origen.getRawQuery() == null
                        && origen.getRawFragment() == null
                        && (origen.getPath().isEmpty() || "/".equals(origen.getPath())),
                "SEGURIDAD_URL debe ser un origen HTTP(S), sin rutas, credenciales ni parámetros");
        SignatureAlgorithm algoritmoFirma = SignatureAlgorithm.from(algoritmo);
        Assert.notNull(algoritmoFirma, "Configure un algoritmo de firma asimétrica válido");
        JdkClientHttpRequestFactory peticiones =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        peticiones.setReadTimeout(Duration.ofSeconds(5));
        RestClient cliente =
                RestClient.builder()
                        .requestFactory(peticiones)
                        .baseUrl(urlSeguridad.replaceAll("/+$", ""))
                        .build();
        JwtDecoder diferido =
                new SupplierJwtDecoder(
                        () -> {
                            Map<String, Object> configuracion =
                                    cliente.get()
                                            .uri("/api/v1/auth/.well-known/openid-configuration")
                                            .retrieve()
                                            .body(
                                                    new ParameterizedTypeReference<
                                                            Map<String, Object>>() {});
                            Assert.notNull(
                                    configuracion, "Seguridad debe publicar su configuración");
                            String emisor = (String) configuracion.get("issuer");
                            String claves = (String) configuracion.get("jwks_uri");
                            Assert.hasText(emisor, "Seguridad debe publicar issuer");
                            Assert.hasText(claves, "Seguridad debe publicar jwks_uri");
                            NimbusJwtDecoder resultado =
                                    NimbusJwtDecoder.withJwkSetUri(claves)
                                            .jwsAlgorithm(algoritmoFirma)
                                            .restOperations(
                                                    new org.springframework.web.client.RestTemplate(
                                                            peticiones))
                                            .build();
                            var conversorClaims = MappedJwtClaimSetConverter.withDefaults(Map.of());
                            resultado.setClaimSetConverter(
                                    claims -> {
                                        // Spring puede completar iat: el contrato de G7 exige que
                                        // venga en el JWT.
                                        if (claims.get("iat") == null)
                                            throw new BadJwtException("El token no contiene iat");
                                        return conversorClaims.convert(claims);
                                    });
                            resultado.setJwtValidator(
                                    new DelegatingOAuth2TokenValidator<>(
                                            new JwtTimestampValidator(Duration.ZERO),
                                            new JwtIssuerValidator(emisor),
                                            new ValidadorTokenDespacho(audiencia)));
                            return resultado;
                        });
        return token -> {
            try {
                return diferido.decode(token);
            } catch (JwtException | JwtDecoderInitializationException error) {
                throw new BadJwtException("No fue posible validar el token", error);
            }
        };
    }

    @Bean
    SecurityFilterChain seguridad(
            HttpSecurity http,
            RespuestasSeguridad respuestas,
            ObjectProvider<ValidadorPerfilRepartidor> perfiles,
            @Value("${springdoc.api-docs.enabled:false}") boolean documentacionHabilitada,
            @Value("${despacho.metricas.usuario:grafana}") String usuarioMetricas,
            @Value("${despacho.metricas.clave:}") String claveMetricas,
            @Value("${despacho.demo.sin-autenticacion:false}") boolean modoDemo,
            @Value("${despacho.demo.usuario-id:00000000-0000-4000-8000-000000000001}")
                    String usuarioDemo)
            throws Exception {
        if (modoDemo) {
            http.addFilterBefore(
                    new FiltroIdentidadDemo(usuarioDemo),
                    org.springframework.security.web.authentication.AnonymousAuthenticationFilter
                            .class);
        }
        http.csrf(configuracion -> configuracion.disable())
                .httpBasic(configuracion -> configuracion.disable())
                .formLogin(configuracion -> configuracion.disable())
                .logout(configuracion -> configuracion.disable())
                .requestCache(configuracion -> configuracion.disable())
                .sessionManagement(
                        configuracion ->
                                configuracion.sessionCreationPolicy(
                                        SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        reglas -> {
                            reglas.requestMatchers(
                                            HttpMethod.GET, "/actuator/health", "/actuator/info")
                                    .permitAll();
                            reglas.requestMatchers(HttpMethod.GET, "/actuator/prometheus")
                                    .access(
                                            (autenticacion, contexto) ->
                                                    new AuthorizationDecision(
                                                            AccesoMetricas.autorizado(
                                                                    contexto.getRequest()
                                                                            .getHeader(
                                                                                    HttpHeaders
                                                                                            .AUTHORIZATION),
                                                                    usuarioMetricas,
                                                                    claveMetricas)));
                            if (documentacionHabilitada) {
                                reglas.requestMatchers(
                                                HttpMethod.GET,
                                                "/v3/api-docs/**",
                                                "/v3/api-docs.yaml",
                                                "/scalar",
                                                "/scalar/scalar.js")
                                        .permitAll();
                            }
                            reglas.requestMatchers(
                                            HttpMethod.POST,
                                            "/internal/v1/capacidad/transferencias",
                                            "/internal/v1/capacidad/reservas",
                                            "/internal/v1/capacidad/reservas/*/liberacion",
                                            "/internal/v1/proyecciones/despachos/*",
                                            "/internal/v1/operacion/consulta-incidencias")
                                    .access(
                                            (autenticacion, contexto) ->
                                                    new AuthorizationDecision(
                                                            servicioInterno(autenticacion.get())))
                                    // El vínculo activo se exige antes del controlador; la
                                    // propiedad de cada recurso sigue siendo obligatoria.
                                    .requestMatchers("/api/v1/repartidor/**")
                                    .access(
                                            (autenticacion, contexto) -> {
                                                ValidadorPerfilRepartidor perfil =
                                                        perfiles.getIfAvailable();
                                                return new AuthorizationDecision(
                                                        perfil != null
                                                                && perfil.permite(
                                                                        autenticacion.get()));
                                            })
                                    .requestMatchers(
                                            "/api/v1/catalogos/motivos-fallo",
                                            "/api/v1/evidencias/**")
                                    .access(
                                            (autenticacion, contexto) ->
                                                    new AuthorizationDecision(
                                                            esTokenDeTipo(
                                                                    autenticacion.get(), "acceso")))
                                    .requestMatchers(
                                            "/api/v1/repartidores/**",
                                            "/api/v1/furgonetas/**",
                                            "/api/v1/jornadas/**",
                                            "/api/v1/flota/**")
                                    .hasRole("GESTOR_DESPACHO")
                                    .anyRequest()
                                    .denyAll();
                        })
                .exceptionHandling(
                        errores ->
                                errores.authenticationEntryPoint(respuestas)
                                        .accessDeniedHandler(respuestas));
        if (!modoDemo) {
            http.oauth2ResourceServer(
                    oauth ->
                            oauth.jwt(
                                            jwt ->
                                                    jwt.jwtAuthenticationConverter(
                                                            convertidorAutenticacion()))
                                    .authenticationEntryPoint(respuestas)
                                    .accessDeniedHandler(respuestas));
        }
        return http.build();
    }

    private JwtAuthenticationConverter convertidorAutenticacion() {
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(
                token -> {
                    List<GrantedAuthority> permisos = new ArrayList<>();
                    if ("servicio".equals(token.getClaimAsString("tipo"))) {
                        permisos.addAll(new JwtGrantedAuthoritiesConverter().convert(token));
                    } else if ("acceso".equals(token.getClaimAsString("tipo"))) {
                        List<String> roles = token.getClaimAsStringList("roles");
                        if (roles != null) {
                            roles.forEach(
                                    rol -> permisos.add(new SimpleGrantedAuthority("ROLE_" + rol)));
                        }
                    }
                    return permisos;
                });
        return convertidor;
    }

    /** Rutas /internal: solo el cliente técnico del propio módulo; la autorización no depende de scopes. */
    private boolean servicioInterno(Authentication identidad) {
        return esTokenDeTipo(identidad, "servicio")
                && "modulo-despacho".equals(identidad.getName());
    }

    private boolean esTokenDeTipo(Authentication identidad, String tipo) {
        return identidad instanceof JwtAuthenticationToken jwt
                && identidad.isAuthenticated()
                && tipo.equals(jwt.getToken().getClaimAsString("tipo"));
    }
}
