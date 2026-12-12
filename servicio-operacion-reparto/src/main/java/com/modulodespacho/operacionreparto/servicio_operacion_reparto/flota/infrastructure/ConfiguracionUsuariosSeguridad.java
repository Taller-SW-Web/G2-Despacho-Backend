package com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.infrastructure;

import com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.application.ConsultaUsuarioSeguridad;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.domain.ConflictoFlota;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad.DestinoSeguridad;
import com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad.ProveedorTokenServicio;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@Profile("!integracion-local")
public class ConfiguracionUsuariosSeguridad {
    @Bean
    ConsultaUsuarioSeguridad consultaUsuarioSeguridad(Environment entorno, Clock reloj) {
        String url = entorno.getProperty("despacho.seguridad.url", "");
        if (url.isBlank())
            return usuario -> {
                throw new ConflictoFlota(
                        503,
                        "DESP_ERROR_SEGURIDAD_NO_DISPONIBLE",
                        "Configura Seguridad antes de vincular una cuenta.");
            };
        var destino =
                DestinoSeguridad.desde(
                        url, entorno.getProperty("despacho.seguridad.clave-apim", ""));
        var cliente = destino.crearClienteRest(Duration.ofSeconds(2), Duration.ofSeconds(3));
        var token =
                new ProveedorTokenServicio(
                        cliente,
                        destino.rutaToken(),
                        entorno.getProperty(
                                "despacho.seguridad.usuarios.cliente-id", "modulo-despacho"),
                        entorno.getProperty("despacho.seguridad.usuarios.cliente-secreto", ""),
                        "usuarios:leer",
                        () -> "",
                        reloj);
        return new UsuarioSeguridadHttp(cliente, destino.prefijoApi(), token);
    }
}
