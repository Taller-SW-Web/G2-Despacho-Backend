package com.modulodespacho.api_gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.reactive.server.WebTestClient;

/** /actuator/prometheus solo responde a la credencial Basic del scraper. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"SEGURIDAD_URL=http://127.0.0.1:1", "METRICAS_CLAVE=clave-prueba"})
@AutoConfigureMetrics
class MetricasPrometheusGatewayTests {

    @LocalServerPort int puerto;

    @Test
    void exigeLaCredencialDelScraper() {
        WebTestClient cliente =
                WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + puerto).build();
        cliente.get().uri("/actuator/health").exchange().expectStatus().isOk();
        cliente.get().uri("/actuator/prometheus").exchange().expectStatus().isUnauthorized();
        cliente.get()
                .uri("/actuator/prometheus")
                .headers(cabeceras -> cabeceras.setBasicAuth("grafana", "otra"))
                .exchange()
                .expectStatus()
                .isUnauthorized();
        cliente.get()
                .uri("/actuator/prometheus")
                .headers(cabeceras -> cabeceras.setBasicAuth("grafana", "clave-prueba"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(
                        cuerpo ->
                                assertThat(cuerpo)
                                        .contains("http_server_requests_seconds")
                                        .contains("application=\"api-gateway\""));
    }
}
