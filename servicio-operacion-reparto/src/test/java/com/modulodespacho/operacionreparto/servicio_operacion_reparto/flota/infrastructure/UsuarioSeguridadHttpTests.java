package com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.infrastructure;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.domain.ConflictoFlota;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class UsuarioSeguridadHttpTests {
    final UUID id = UUID.randomUUID();
    final RestClient.Builder constructor = RestClient.builder().baseUrl("http://seguridad");
    final MockRestServiceServer servidor = MockRestServiceServer.bindTo(constructor).build();
    final UsuarioSeguridadHttp cliente =
            new UsuarioSeguridadHttp(constructor.build(), "/api/v1", () -> "token-propio");

    @Test
    void consultaSoloConTokenPropioYNoExigeRolesNiDocumento() {
        servidor.expect(requestTo("http://seguridad/api/v1/usuarios/" + id))
                .andExpect(header("Authorization", "Bearer token-propio"))
                .andRespond(
                        withSuccess(
                                "{\"id\":\"" + id + "\",\"estado\":\"ACTIVO\",\"roles\":[]}",
                                MediaType.APPLICATION_JSON));
        cliente.exigirActivo(id);
        servidor.verify();
    }

    @Test
    void rechazaCuentasNoActivasSinExponerEstadoPersonal() {
        for (String estado : java.util.List.of("INACTIVO", "BLOQUEADO", "PENDIENTE_VERIFICACION")) {
            servidor.reset();
            servidor.expect(anything())
                    .andRespond(
                            withSuccess(
                                    "{\"id\":\"" + id + "\",\"estado\":\"" + estado + "\"}",
                                    MediaType.APPLICATION_JSON));
            comprobar(409);
        }
    }

    @Test
    void traduceNoEncontradoCredencialesCaidasYRedirecciones() {
        for (int estado : new int[] {404, 401, 403, 429, 500, 302}) {
            servidor.reset();
            servidor.expect(anything()).andRespond(withStatus(HttpStatusCode.valueOf(estado)));
            comprobar(estado == 404 ? 409 : 503);
        }
    }

    @Test
    void noConfiaEnIdentidadAjenaNiRespuestasIncompletas() {
        for (String cuerpo :
                java.util.List.of(
                        "{}",
                        "{malformado",
                        "[]",
                        "{\"id\":\"" + UUID.randomUUID() + "\",\"estado\":\"ACTIVO\"}",
                        "{\"id\":\"" + id + "\",\"estado\":\"DESCONOCIDO\"}")) {
            servidor.reset();
            servidor.expect(anything()).andRespond(withSuccess(cuerpo, MediaType.APPLICATION_JSON));
            comprobar(502);
        }
    }

    @Test
    void sinCredencialNoEnviaLaPeticion() {
        var sinToken = new UsuarioSeguridadHttp(constructor.build(), "/api/v1", () -> "");
        assertThatThrownBy(() -> sinToken.exigirActivo(id))
                .isInstanceOfSatisfying(
                        ConflictoFlota.class, e -> assertThat(e.estado()).isEqualTo(503));
        servidor.verify();
    }

    private void comprobar(int estado) {
        assertThatThrownBy(() -> cliente.exigirActivo(id))
                .isInstanceOfSatisfying(
                        ConflictoFlota.class, e -> assertThat(e.estado()).isEqualTo(estado));
        servidor.verify();
    }

    @Test
    void obtieneTokenConScopeExactoYLoReutilizaSinCredencialHumana() {
        servidor.expect(requestTo("http://seguridad/api/v1/auth/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.containsString(
                                                "scope=usuarios%3Aleer")))
                .andRespond(
                        withSuccess(
                                "{\"accessToken\":\"a.b.c\",\"tokenType\":\"Bearer\","
                                        + "\"expiresIn\":3600,\"scopes\":[\"usuarios:leer\"]}",
                                MediaType.APPLICATION_JSON));
        for (int i = 0; i < 2; i++) {
            servidor.expect(requestTo("http://seguridad/api/v1/usuarios/" + id))
                    .andExpect(header("Authorization", "Bearer a.b.c"))
                    .andRespond(
                            withSuccess(
                                    "{\"id\":\"" + id + "\",\"estado\":\"ACTIVO\"}",
                                    MediaType.APPLICATION_JSON));
        }
        var rest = constructor.build();
        var credencial =
                new com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad
                        .ProveedorTokenServicio(
                        rest,
                        "modulo-despacho",
                        "secreto-ficticio",
                        "usuarios:leer",
                        () -> "",
                        java.time.Clock.systemUTC());
        var real = new UsuarioSeguridadHttp(rest, "/api/v1", credencial);
        real.exigirActivo(id);
        real.exigirActivo(id);
        servidor.verify();
    }
}
