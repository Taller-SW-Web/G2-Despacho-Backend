package com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.infrastructure;

import com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.application.ConsultaUsuarioSeguridad;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.domain.ConflictoFlota;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Consulta mínima de identidad; nunca registra ni conserva el perfil personal recibido. */
public class UsuarioSeguridadHttp implements ConsultaUsuarioSeguridad {
    private final RestClient cliente;
    private final String prefijo;
    private final Supplier<String> token;

    public UsuarioSeguridadHttp(RestClient cliente, String prefijo, Supplier<String> token) {
        this.cliente = cliente;
        this.prefijo = prefijo;
        this.token = token;
    }

    @Override
    public void exigirActivo(UUID usuario) {
        try {
            String credencial = token.get();
            if (credencial == null || credencial.isBlank()) throw indisponible();
            cliente.get()
                    .uri(prefijo + "/usuarios/{id}", usuario)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + credencial)
                    .exchange(
                            (peticion, respuesta) -> {
                                int estado = respuesta.getStatusCode().value();
                                if (estado == 404) throw noHabilitado();
                                if (estado != 200) throw indisponible();
                                byte[] contenido = respuesta.getBody().readNBytes(65_537);
                                if (contenido.length > 65_536) throw invalida();
                                JsonNode cuerpo;
                                try {
                                    cuerpo =
                                            tools.jackson.databind.json.JsonMapper.builder()
                                                    .build()
                                                    .readTree(contenido);
                                } catch (RuntimeException error) {
                                    throw invalida();
                                }
                                if (cuerpo == null
                                        || !cuerpo.isObject()
                                        || !cuerpo.path("id").isTextual()
                                        || !cuerpo.path("estado").isTextual()) throw invalida();
                                UUID recibido;
                                try {
                                    recibido = UUID.fromString(cuerpo.path("id").asText());
                                } catch (IllegalArgumentException error) {
                                    throw invalida();
                                }
                                if (!usuario.equals(recibido)) throw invalida();
                                if (!java.util.Set.of(
                                                "ACTIVO",
                                                "INACTIVO",
                                                "BLOQUEADO",
                                                "PENDIENTE_VERIFICACION")
                                        .contains(cuerpo.path("estado").asText())) throw invalida();
                                if (!"ACTIVO".equals(cuerpo.path("estado").asText()))
                                    throw noHabilitado();
                                return null;
                            });
        } catch (ConflictoFlota error) {
            throw error;
        } catch (RuntimeException error) {
            throw indisponible();
        }
    }

    private static ConflictoFlota noHabilitado() {
        return new ConflictoFlota(
                409,
                "DESP_ERROR_USUARIO_NO_HABILITADO",
                "La cuenta indicada no está disponible para vinculación.");
    }

    private static ConflictoFlota invalida() {
        return new ConflictoFlota(
                502,
                "DESP_ERROR_RESPUESTA_SEGURIDAD_INVALIDA",
                "No se pudo verificar la cuenta en Seguridad.");
    }

    private static ConflictoFlota indisponible() {
        return new ConflictoFlota(
                503,
                "DESP_ERROR_SEGURIDAD_NO_DISPONIBLE",
                "No se pudo consultar Seguridad. Intenta nuevamente.");
    }
}
