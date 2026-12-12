package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.programacion.infrastructure;

import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.errores.ErrorDeNegocio;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Consulta administrativa local: no depende de incidencias ni consulta bases de otros servicios. */
@Repository
@Profile("!integracion-local")
public class ConsultaDetalleDespacho {
    private final JdbcClient sql;

    public ConsultaDetalleDespacho(JdbcClient sql) {
        this.sql = sql;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Detalle consultar(UUID id) {
        var base =
                sql.sql(
                                """
                SELECT d.*, z.nombre AS zona_nombre FROM despachos d
                LEFT JOIN zonas z ON z.id=d.zona_id WHERE d.id=:id
                """)
                        .param("id", id)
                        .query(
                                (r, i) ->
                                        new Datos(
                                                id,
                                                r.getString("codigo_operativo"),
                                                r.getString("codigo_rastreo_interno"),
                                                r.getString("pedido_id"),
                                                r.getString("estado"),
                                                r.getInt("version"),
                                                r.getBoolean("es_simulado"),
                                                r.getObject("zona_id", UUID.class),
                                                r.getString("zona_nombre"),
                                                r.getObject("fecha_programada", LocalDate.class),
                                                r.getString("destinatario_nombre"),
                                                r.getString("destinatario_telefono"),
                                                r.getString("direccion"),
                                                r.getString("referencia"),
                                                r.getString("distrito"),
                                                r.getString("codigo_postal"),
                                                r.getBigDecimal("peso_kg"),
                                                r.getBigDecimal("volumen_m3"),
                                                r.getInt("cantidad_paquetes"),
                                                r.getInt("numero_intentos"),
                                                r.getString("repartidor_id_externo"),
                                                r.getString("asignacion_diaria_id_externa"),
                                                r.getString("observacion_asignacion"),
                                                r.getObject("creado_en", OffsetDateTime.class)
                                                        .toInstant(),
                                                r.getObject("actualizado_en", OffsetDateTime.class)
                                                        .toInstant()))
                        .optional()
                        .orElseThrow(
                                () ->
                                        ErrorDeNegocio.de(
                                                404,
                                                "DESP_ERROR_DESPACHO_NO_ENCONTRADO",
                                                "El despacho no existe"));
        var historial =
                sql.sql(
                                """
                SELECT id,tipo_operacion,estado_anterior,estado_nuevo,funcionalidad_origen,
                    ejecutor_tipo,ejecutor_id,origen,motivo_codigo,observaciones,registrado_en
                FROM historial_estados_despacho WHERE despacho_id=:id ORDER BY registrado_en,id
                """)
                        .param("id", id)
                        .query(
                                (r, i) ->
                                        new EntradaHistorial(
                                                r.getObject("id", UUID.class),
                                                r.getString("tipo_operacion"),
                                                r.getString("estado_anterior"),
                                                r.getString("estado_nuevo"),
                                                r.getString("funcionalidad_origen"),
                                                r.getString("ejecutor_tipo"),
                                                r.getString("ejecutor_id"),
                                                r.getString("origen"),
                                                r.getString("motivo_codigo"),
                                                r.getString("observaciones"),
                                                r.getObject("registrado_en", OffsetDateTime.class)
                                                        .toInstant()))
                        .list();
        return new Detalle(base, historial);
    }

    public record Detalle(Datos despacho, List<EntradaHistorial> historial) {}

    public record Datos(
            UUID idDespacho,
            String codigoOperativo,
            String codigoRastreoInterno,
            String idPedido,
            String estado,
            int version,
            boolean esSimulacion,
            UUID idZona,
            String nombreZona,
            LocalDate fechaProgramada,
            String destinatario,
            String telefono,
            String direccion,
            String referencia,
            String distrito,
            String codigoPostal,
            BigDecimal pesoKg,
            BigDecimal volumenM3,
            int cantidadPaquetes,
            int numeroIntentos,
            String idRepartidor,
            String idJornada,
            String observacionAsignacion,
            Instant creadoEn,
            Instant actualizadoEn) {}

    public record EntradaHistorial(
            UUID id,
            String tipoOperacion,
            String estadoAnterior,
            String estadoNuevo,
            String funcionalidadOrigen,
            String ejecutorTipo,
            String ejecutorId,
            String origen,
            String motivoCodigo,
            String observaciones,
            Instant registradoEn) {}
}
