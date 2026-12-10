package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ModelosRuta {
    private ModelosRuta() {}

    public record Parada(
            UUID idDespacho,
            String codigoOperativo,
            String codigoRastreoInterno,
            String estado,
            int posicion,
            int version,
            String destinatario,
            String direccion,
            BigDecimal pesoKg,
            BigDecimal volumenM3,
            int cantidadPaquetes,
            Instant actualizadoEn,
            String idPedido,
            String idRepartidor,
            boolean reasignacionEnProceso,
            boolean cancelacionEnProceso) {
        public Parada conPosicion(int nuevaPosicion) {
            return new Parada(
                    idDespacho,
                    codigoOperativo,
                    codigoRastreoInterno,
                    estado,
                    nuevaPosicion,
                    version,
                    destinatario,
                    direccion,
                    pesoKg,
                    volumenM3,
                    cantidadPaquetes,
                    actualizadoEn,
                    idPedido,
                    idRepartidor,
                    reasignacionEnProceso,
                    cancelacionEnProceso);
        }
    }

    public record Ruta(
            String idJornada,
            String estadoJornada,
            List<Parada> despachos,
            String versionRuta,
            Instant consultadoEn) {}

    public record Posicion(
            @NotNull UUID idDespacho, @NotNull @Min(1) @Max(32767) Integer posicion) {}

    public record Secuencia(@NotNull @Size(max = 1000) List<@NotNull @Valid Posicion> despachos) {}
}
