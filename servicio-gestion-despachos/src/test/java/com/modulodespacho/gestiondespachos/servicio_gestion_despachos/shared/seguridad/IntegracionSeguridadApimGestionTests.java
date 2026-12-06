package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.infrastructure.ProveedorTokenOperacion;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/** Comprueba descubrimiento, JWKS y emisión de tokens técnicos contra una pasarela APIM. */
class IntegracionSeguridadApimGestionTests {

    private static final String CLAVE_APIM = "clave-apim-gestion-prueba";
    private static final RSAKey CLAVE_RSA = generarClave();
    private static final AtomicReference<String> CLAVE_EN_JWKS_EXTERNO =
            new AtomicReference<>("NO_LLAMADO");
    private static final AtomicReference<String> ULTIMA_RUTA_TOKEN = new AtomicReference<>();
    private static final HttpServer SERVIDOR_JWKS = iniciarJwksExterno();
    private static final HttpServer SERVIDOR_APIM = iniciarApim();

    @Test
    void normalizaUrlDirectaYApimConPrefijo() {
        var directo = DestinoSeguridad.desde("https://g7-auth-service.onrender.com", null);
        assertThat(directo.origen()).isEqualTo("https://g7-auth-service.onrender.com");
        assertThat(directo.rutaOpenId()).isEqualTo("/api/v1/auth/.well-known/openid-configuration");
        assertThat(directo.rutaToken()).isEqualTo("/api/v1/auth/token");
        assertThat(directo.tieneClaveApim()).isFalse();

        var apim =
                DestinoSeguridad.desde(
                        "https://g7-seguridad-apim.azure-api.net/seguridad/v1/",
                        "  " + CLAVE_APIM + "  ");
        assertThat(apim.origen()).isEqualTo("https://g7-seguridad-apim.azure-api.net");
        assertThat(apim.rutaOpenId())
                .isEqualTo("/seguridad/v1/auth/.well-known/openid-configuration");
        assertThat(apim.rutaToken()).isEqualTo("/seguridad/v1/auth/token");
        assertThat(apim.claveApim()).isEqualTo(CLAVE_APIM);
        assertThat(apim.mismoOrigen(URI.create("https://g7-seguridad-apim.azure-api.net/jwks")))
                .isTrue();
        assertThat(apim.mismoOrigen(URI.create("https://g7-auth-service.onrender.com/jwks")))
                .isFalse();

        assertThatThrownBy(
                        () ->
                                DestinoSeguridad.desde(
                                        "https://seguridad.example/seguridad/../malo", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void descubreValidaJwtYEmitenTokensUsandoPrefijoYCabeceraApim() throws Exception {
        String urlApim =
                "http://127.0.0.1:" + SERVIDOR_APIM.getAddress().getPort() + "/seguridad/v1";
        JwtDecoder decodificador =
                new ConfiguracionSeguridad()
                        .decodificadorJwt(urlApim, CLAVE_APIM, "api-despacho", "RS256");

        String jwt = firmarTokenServicio();
        Jwt validado = decodificador.decode(jwt);
        assertThat(validado.getSubject()).isEqualTo("modulo-despacho");
        assertThat(CLAVE_EN_JWKS_EXTERNO.get()).isNull();

        DestinoSeguridad destino = DestinoSeguridad.desde(urlApim, CLAVE_APIM);
        var cliente = destino.crearClienteRest(Duration.ofSeconds(2), Duration.ofSeconds(3));

        ProveedorTokenServicio proveedorServicio =
                new ProveedorTokenServicio(
                        cliente,
                        destino.rutaToken(),
                        "modulo-despacho",
                        "secreto-prueba",
                        "productos:fisicos:leer",
                        () -> "",
                        Clock.systemUTC());
        String tokenServicio = proveedorServicio.get();
        assertThat(decodificador.decode(tokenServicio).getSubject()).isEqualTo("modulo-despacho");
        assertThat(ULTIMA_RUTA_TOKEN.get()).isEqualTo("/seguridad/v1/auth/token");

        ULTIMA_RUTA_TOKEN.set(null);
        ProveedorTokenOperacion proveedorOperacion =
                new ProveedorTokenOperacion(
                        cliente,
                        destino.rutaToken(),
                        "modulo-despacho",
                        () -> "secreto-prueba",
                        () -> "",
                        Clock.systemUTC());
        String tokenOperacion = proveedorOperacion.get();
        assertThat(decodificador.decode(tokenOperacion).getSubject()).isEqualTo("modulo-despacho");
        assertThat(ULTIMA_RUTA_TOKEN.get()).isEqualTo("/seguridad/v1/auth/token");
    }

    private static String firmarTokenServicio() throws Exception {
        Instant ahora = Instant.now();
        String emisor = "http://127.0.0.1:" + SERVIDOR_JWKS.getAddress().getPort() + "/api/v1/auth";
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(emisor)
                        .subject("modulo-despacho")
                        .audience(List.of("api-despacho"))
                        .claim("tipo", "servicio")
                        .claim("scope", "productos:fisicos:leer")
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
            return new RSAKeyGenerator(2048).keyID("kid-gestion-apim").generate();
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
                        CLAVE_EN_JWKS_EXTERNO.set(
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
                        String clave =
                                solicitud
                                        .getRequestHeaders()
                                        .getFirst(DestinoSeguridad.CABECERA_CLAVE_APIM);
                        if (!CLAVE_APIM.equals(clave)) {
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
                        byte[] cuerpo;
                        if ("/seguridad/v1/auth/.well-known/openid-configuration".equals(ruta)) {
                            String baseJwks =
                                    "http://127.0.0.1:" + SERVIDOR_JWKS.getAddress().getPort();
                            cuerpo =
                                    ("{\"issuer\":\""
                                                    + baseJwks
                                                    + "/api/v1/auth\",\"jwks_uri\":\""
                                                    + baseJwks
                                                    + "/api/v1/auth/.well-known/jwks.json\"}")
                                            .getBytes(StandardCharsets.UTF_8);
                        } else if ("/seguridad/v1/auth/token".equals(ruta)) {
                            ULTIMA_RUTA_TOKEN.set(ruta);
                            try {
                                String jwt = firmarTokenServicio();
                                cuerpo =
                                        ("{\"accessToken\":\""
                                                        + jwt
                                                        + "\",\"tokenType\":\"Bearer\",\"expiresIn\":3600,"
                                                        + "\"scopes\":[\"productos:fisicos:leer\"]}")
                                                .getBytes(StandardCharsets.UTF_8);
                            } catch (Exception error) {
                                throw new IOException(error);
                            }
                        } else {
                            solicitud.sendResponseHeaders(404, -1);
                            solicitud.close();
                            return;
                        }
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

    @AfterAll
    static void cerrar() {
        SERVIDOR_APIM.stop(0);
        SERVIDOR_JWKS.stop(0);
    }
}
