package com.modulodespacho.operacionreparto.servicio_operacion_reparto.campo.api;

import com.modulodespacho.operacionreparto.servicio_operacion_reparto.campo.application.OperacionCampo;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.jornadas.domain.DatosJornada.Jornada;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.jornadas.domain.ErrorJornada;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** ES-F03-09: regularización manual, por el gestor, de una jornada de un día anterior que quedó abierta. */
@RestController
@Profile("!integracion-local")
@PreAuthorize("hasRole('GESTOR_DESPACHO')")
public class ControladorRegularizacionJornadas {
    private final OperacionCampo campo;

    public ControladorRegularizacionJornadas(OperacionCampo campo) {
        this.campo = campo;
    }

    @PostMapping("/api/v1/jornadas/{id}/regularizacion")
    public Jornada regularizar(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt token,
            @RequestBody(required = false) String cuerpo) {
        if (cuerpo != null && !cuerpo.isBlank())
            throw new ErrorJornada(
                    400, "DESP_ERROR_CAMPOS_INVALIDOS", "La regularización no recibe cuerpo.");
        return campo.regularizarJornada(id, gestor(token));
    }

    private static UUID gestor(Jwt token) {
        try {
            return UUID.fromString(token.getSubject());
        } catch (IllegalArgumentException | NullPointerException error) {
            throw new ErrorJornada(
                    403,
                    "DESP_ERROR_IDENTIDAD_INVALIDA",
                    "La identidad no permite registrar la operación.");
        }
    }
}
