package com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AccesoMetricasTests {

    private static String basic(String valor) {
        return "Basic "
                + Base64.getEncoder().encodeToString(valor.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void aceptaSoloLaCredencialConfigurada() {
        assertThat(AccesoMetricas.autorizado(basic("grafana:s3creta"), "grafana", "s3creta"))
                .isTrue();
        assertThat(AccesoMetricas.autorizado(basic("grafana:otra"), "grafana", "s3creta"))
                .isFalse();
        assertThat(AccesoMetricas.autorizado(basic("otro:s3creta"), "grafana", "s3creta"))
                .isFalse();
        assertThat(AccesoMetricas.autorizado("Bearer s3creta", "grafana", "s3creta")).isFalse();
        assertThat(AccesoMetricas.autorizado("Basic %%%", "grafana", "s3creta")).isFalse();
        assertThat(AccesoMetricas.autorizado(null, "grafana", "s3creta")).isFalse();
    }

    @Test
    void sinClaveConfiguradaNadieEntra() {
        assertThat(AccesoMetricas.autorizado(basic("grafana:"), "grafana", "")).isFalse();
        assertThat(AccesoMetricas.autorizado(basic("grafana:null"), "grafana", null)).isFalse();
    }
}
