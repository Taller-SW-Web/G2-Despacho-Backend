package com.modulodespacho.api_gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.modulodespacho.api_gateway.seguridad.DestinoSeguridad;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Comprueba la integración del Gateway con la pasarela APIM de Seguridad (prefijo y clave). */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"INTERNO_SECRETO=secreto-interno", "SEGURIDAD_APIM_KEY=clave-apim-prueba"})
@ActiveProfiles("render")
class IntegracionSeguridadApimGatewayTests {

    private static final String CLAVE_APIM = "clave-apim-prueba";
    private static final RSAKey CLAVE_RSA = generarClave();
    private static final AtomicReference<String> ULTIMA_SOLICITUD_APIM = new AtomicReference<>();
    private static final AtomicReference<String> CLAVE_RECIBIDA_JWKS_EXTERNO =
            new AtomicReference<>("NO_LLAMADO");
    private static final HttpServer SERVIDOR_JWKS_EXTERNO = iniciarJwksExterno();
    private static final HttpServer SERVIDOR_APIM = iniciarApim();

    @LocalServerPort int puerto;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propiedades) {
        propiedades.add(
                "SEGURIDAD_URL",
                () -> "http://127.0.0.1:" + SERVIDOR_APIM.getAddress().getPort() + "/seguridad/v1");
    }

    @Test
    void normalizaUrlDirectaYUrlConPrefijoApim() {
        var directo = DestinoSeguridad.desde("https://g7-auth-service.onrender.com/", "");
        assertThat(directo.origen()).isEqualTo("https://g7-auth-service.onrender.com");
        assertThat(directo.prefijoApi()).isEqualTo("/api/v1");
        assertThat(directo.requiereReescritura()).isFalse();
        assertThat(directo.tieneClaveApim()).isFalse();
        assertThat(directo.rutaOpenId()).isEqualTo("/api/v1/auth/.well-known/openid-configuration");

        var apim =
                DestinoSeguridad.desde(
                        "https://g7-seguridad-apim.azure-api.net/seguridad/v1/", " clave ");
        assertThat(apim.origen()).isEqualTo("https://g7-seguridad-apim.azure-api.net");
        assertThat(apim.prefijoApi()).isEqualTo("/seguridad/v1");
        assertThat(apim.requiereReescritura()).isTrue();
        assertThat(apim.claveApim()).isEqualTo("clave");
        assertThat(apim.rutaOpenId())
                .isEqualTo("/seguridad/v1/auth/.well-known/openid-configuration");
        assertThat(apim.mismoOrigen(URI.create("https://g7-seguridad-apim.azure-api.net/jwks")))
                .isTrue();
        assertThat(apim.mismoOrigen(URI.create("https://g7-auth-service.onrender.com/jwks")))
                .isFalse();

        assertThatThrownBy(
                        () ->
                                DestinoSeguridad.desde(
                                        "https://seguridad.example/seguridad/../otro", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DestinoSeguridad.desde("https://seguridad.example?x=1", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reescribeRutasAccesoInyectaClaveApimYValidaJwtSinFiltrarClaveAJwksExterno()
            throws Exception {
        var cliente = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + puerto).build();
        cliente.post()
                .uri("/api/v1/auth/login")
                .header("Origin", "https://despacho-repartidor.vercel.app")
                .header("Content-Type", "application/json")
                .header(DestinoSeguridad.CABECERA_CLAVE_APIM, "clave-falsa-del-cliente")
                .bodyValue("{\"correo\":\"gestor@despacho.pe\"}")
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(
                        "Access-Control-Allow-Origin", "https://despacho-repartidor.vercel.app");
        assertThat(ULTIMA_SOLICITUD_APIM.get())
                .contains(
                        "POST /seguridad/v1/auth/login",
                        "apim=" + CLAVE_APIM,
                        "interno=null",
                        "origin=null");

        String jwt = firmarTokenAcceso();
        cliente.get()
                .uri("/api/v1/auth/me")
                .header("Authorization", "Bearer " + jwt)
                .exchange()
                .expectStatus()
                .isOk();
        assertThat(ULTIMA_SOLICITUD_APIM.get())
                .contains("GET /seguridad/v1/auth/me", "apim=" + CLAVE_APIM);
        assertThat(CLAVE_RECIBIDA_JWKS_EXTERNO.get()).isNull();
    }

    private static String firmarTokenAcceso() throws Exception {
        Instant ahora = Instant.now();
        String emisor =
                "http://127.0.0.1:" + SERVIDOR_JWKS_EXTERNO.getAddress().getPort() + "/api/v1/auth";
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(emisor)
                        .subject("usuario-prueba")
                        .audience(List.of("api-despacho"))
                        .claim("tipo", "acceso")
                        .claim("roles", List.of("GESTOR_DESPACHO"))
                        .issueTime(Date.from(ahora))
                        .expirationTime(Date.from(ahora.plusSeconds(300)))
                        .build();
        SignedJWT firmado =
                new SignedJWT(
                        new JWSHeader.Builder(JWSAlgorithm.RS256)
                                .keyID(CLAVE_RSA.getKeyID())
                                .build(),
                        claims);
        firmado.sign(new RSASSASigner(CLAVE_RSA));
        return firmado.serialize();
    }

    private static RSAKey generarClave() {
        try {
            return new RSAKeyGenerator(2048).keyID("kid-apim-test").generate();
        } catch (Exception error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static HttpServer iniciarJwksExterno() {
        try {
            var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext(
                    "/api/v1/auth/.well-known/jwks.json",
                    solicitud -> {
                        CLAVE_RECIBIDA_JWKS_EXTERNO.set(
                                solicitud
                                        .getRequestHeaders()
                                        .getFirst(DestinoSeguridad.CABECERA_CLAVE_APIM));
                        byte[] cuerpo =
                                new JWKSet(CLAVE_RSA.toPublicJWK())
                                        .toString()
                                        .getBytes(StandardCharsets.UTF_8);
                        solicitud.getResponseHeaders().set("Content-Type", "application/json");
                        solicitud.sendResponseHeaders(200, cuerpo.length);
                        try (var salida = solicitud.getResponseBody()) {
                            salida.write(cuerpo);
                        }
                        solicitud.close();
                    });
            servidor.start();
            return servidor;
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static HttpServer iniciarApim() {
        try {
            var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            servidor.createContext(
                    "/seguridad/v1/auth",
                    solicitud -> {
                        String recibida =
                                solicitud
                                        .getRequestHeaders()
                                        .getFirst(DestinoSeguridad.CABECERA_CLAVE_APIM);
                        if (!CLAVE_APIM.equals(recibida)) {
                            byte[] denegado =
                                    "{\"statusCode\":401}".getBytes(StandardCharsets.UTF_8);
                            solicitud.getResponseHeaders().set("Content-Type", "application/json");
                            solicitud.sendResponseHeaders(401, denegado.length);
                            try (var salida = solicitud.getResponseBody()) {
                                salida.write(denegado);
                            }
                            solicitud.close();
                            return;
                        }
                        String ruta = solicitud.getRequestURI().getPath();
                        if ("/seguridad/v1/auth/.well-known/openid-configuration".equals(ruta)) {
                            String baseJwks =
                                    "http://127.0.0.1:"
                                            + SERVIDOR_JWKS_EXTERNO.getAddress().getPort();
                            byte[] oidc =
                                    ("{\"issuer\":\""
                                                    + baseJwks
                                                    + "/api/v1/auth\",\"jwks_uri\":\""
                                                    + baseJwks
                                                    + "/api/v1/auth/.well-known/jwks.json\"}")
                                            .getBytes(StandardCharsets.UTF_8);
                            solicitud.getResponseHeaders().set("Content-Type", "application/json");
                            solicitud.sendResponseHeaders(200, oidc.length);
                            try (var salida = solicitud.getResponseBody()) {
                                salida.write(oidc);
                            }
                            solicitud.close();
                            return;
                        }
                        ULTIMA_SOLICITUD_APIM.set(
                                solicitud.getRequestMethod()
                                        + " "
                                        + ruta
                                        + " apim="
                                        + recibida
                                        + " interno="
                                        + solicitud
                                                .getRequestHeaders()
                                                .getFirst("X-Despacho-Interno")
                                        + " origin="
                                        + solicitud.getRequestHeaders().getFirst("Origin"));
                        byte[] ok = "{}".getBytes(StandardCharsets.UTF_8);
                        solicitud.getResponseHeaders().set("Content-Type", "application/json");
                        solicitud.sendResponseHeaders(200, ok.length);
                        try (var salida = solicitud.getResponseBody()) {
                            salida.write(ok);
                        }
                        solicitud.close();
                    });
            servidor.start();
            return servidor;
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    @AfterAll
    static void cerrar() {
        SERVIDOR_APIM.stop(0);
        SERVIDOR_JWKS_EXTERNO.stop(0);
    }
}
