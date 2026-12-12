package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FechaProgramadaTests {
    @Test
    void usaFechaDeLimaYSaltaElFinDeSemana() {
        assertThat(
                        RecibirSolicitudDespacho.fechaProgramada(
                                Instant.parse("2026-10-17T02:00:00Z"), 1))
                .isEqualTo(LocalDate.of(2026, 10, 19));
    }

    @Test
    void plazoCeroConservaHoyInclusoEnFinDeSemana() {
        assertThat(
                        RecibirSolicitudDespacho.fechaProgramada(
                                Instant.parse("2026-10-17T12:00:00Z"), 0))
                .isEqualTo(LocalDate.of(2026, 10, 17));
    }

    @Test
    void noExcluyeFeriadosNiAplicaCorteEnLaLineaBaseAprobada() {
        assertThat(
                        RecibirSolicitudDespacho.fechaProgramada(
                                Instant.parse("2026-12-24T23:59:00Z"), 1))
                .isEqualTo(LocalDate.of(2026, 12, 25));
    }
}
