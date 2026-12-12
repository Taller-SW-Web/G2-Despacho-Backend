package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.api;

import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.infrastructure.ConsultaDetalleDespacho;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.errores.ErrorDeNegocio;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("!integracion-local")
public class ControladorDetalleDespacho {
    private final ConsultaDetalleDespacho consulta;

    public ControladorDetalleDespacho(ConsultaDetalleDespacho consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/api/v1/despachos/{idDespacho}")
    public ResponseEntity<ConsultaDetalleDespacho.Detalle> consultar(
            @PathVariable String idDespacho, HttpServletRequest solicitud) {
        if (!solicitud.getParameterMap().isEmpty())
            throw SolicitudesProgramacion.invalido(
                    "parametros", "Esta operación no admite parámetros de consulta");
        UUID id;
        try {
            id = UUID.fromString(idDespacho);
        } catch (IllegalArgumentException error) {
            throw ErrorDeNegocio.de(
                    404, "DESP_ERROR_DESPACHO_NO_ENCONTRADO", "El despacho no existe");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(consulta.consultar(id));
    }
}
