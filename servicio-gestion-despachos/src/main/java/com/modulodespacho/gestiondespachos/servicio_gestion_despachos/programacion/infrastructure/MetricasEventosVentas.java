package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.infrastructure;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Síntoma de negocio: avisos de estado que Ventas todavía no confirmó. Si crecen, el comprador ve
 * en Marketplace un estado de pedido desactualizado. Cada lectura consulta la bandeja
 * eventos_salientes; el scraper la hace una vez por minuto.
 */
@Component
class MetricasEventosVentas implements MeterBinder {

    private final JdbcClient sql;

    MetricasEventosVentas(JdbcClient sql) {
        this.sql = sql;
    }

    @Override
    public void bindTo(MeterRegistry registro) {
        for (String estado : new String[] {"PENDIENTE", "ENVIO_FALLIDO"}) {
            Gauge.builder("despacho.eventos.ventas", () -> contar(estado))
                    .description("Eventos hacia Ventas sin confirmar, por estado de envío")
                    .tag("estado", estado)
                    .register(registro);
        }
        Gauge.builder("despacho.eventos.ventas.pendiente.antiguedad", this::antiguedadPendiente)
                .description("Antigüedad del evento pendiente más viejo hacia Ventas")
                .baseUnit("seconds")
                .register(registro);
    }

    private long contar(String estado) {
        return sql.sql(
                        "SELECT count(*) FROM eventos_salientes WHERE destino = 'VENTAS' AND"
                                + " estado_envio = :estado")
                .param("estado", estado)
                .query(Long.class)
                .single();
    }

    private double antiguedadPendiente() {
        return sql.sql(
                        "SELECT coalesce(extract(epoch FROM now() - min(creado_en)), 0) FROM"
                                + " eventos_salientes WHERE destino = 'VENTAS' AND estado_envio ="
                                + " 'PENDIENTE'")
                .query(Double.class)
                .single();
    }
}
