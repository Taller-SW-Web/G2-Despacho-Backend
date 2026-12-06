package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.infrastructure;

import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.CatalogoMotivosFallo;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.ConsultarDetalleIncidencia;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.ConsultarEntregasFallidas;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.LectorDatosOperativos;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.LectorDetalleIncidencia;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.incidencias.application.LectorIncidenciasLocales;
import com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.seguridad.DestinoSeguridad;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@Profile("!integracion-local")
public class ConfiguracionConsultaFallidos {

    @Bean(destroyMethod = "close")
    ExecutorService consultasDetalle() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    ConsultarDetalleIncidencia consultarDetalleIncidencia(
            LectorDetalleIncidencia locales,
            LectorDatosOperativos operacion,
            ExecutorService consultasDetalle) {
        return new ConsultarDetalleIncidencia(
                locales, operacion, Clock.systemUTC(), consultasDetalle);
    }

    @Bean
    LectorDatosOperativos lectorDatosOperativos(
            @Value("${despacho.operacion.url}") String url, Environment entorno) {
        URI origen = URI.create(url);
        Assert.isTrue(
                ("http".equalsIgnoreCase(origen.getScheme())
                                || "https".equalsIgnoreCase(origen.getScheme()))
                        && origen.getHost() != null
                        && origen.getRawUserInfo() == null
                        && origen.getRawQuery() == null
                        && origen.getRawFragment() == null
                        && (origen.getPath().isEmpty() || origen.getPath().equals("/")),
                "OPERACION_REPARTO_URL debe ser un origen HTTP(S) sin rutas, credenciales ni parámetros");
        JdkClientHttpRequestFactory peticiones =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .connectTimeout(Duration.ofSeconds(1))
                                .followRedirects(HttpClient.Redirect.NEVER)
                                .build());
        peticiones.setReadTimeout(Duration.ofSeconds(2));
        RestClient cliente =
                RestClient.builder()
                        .baseUrl(url.replaceAll("/+$", ""))
                        .requestFactory(peticiones)
                        .build();
        if (entorno.getProperty("despacho.demo.sin-autenticacion", Boolean.class, false)) {
            return new OperacionIncidenciasHttp(cliente, () -> "", true);
        }
        DestinoSeguridad destinoSeguridad =
                DestinoSeguridad.desde(
                        entorno.getRequiredProperty("despacho.seguridad.url"),
                        entorno.getProperty("despacho.seguridad.clave-apim", ""));
        RestClient seguridad =
                destinoSeguridad.crearClienteRest(Duration.ofSeconds(2), Duration.ofSeconds(3));
        ProveedorTokenOperacion credenciales =
                new ProveedorTokenOperacion(
                        seguridad,
                        destinoSeguridad.rutaToken(),
                        entorno.getProperty("despacho.operacion.cliente-id", "modulo-despacho"),
                        () -> entorno.getProperty("despacho.operacion.cliente-secreto", ""),
                        () -> entorno.getProperty("despacho.operacion.token-servicio", ""),
                        Clock.systemUTC());
        return new OperacionIncidenciasHttp(cliente, credenciales);
    }

    @Bean
    ConsultarEntregasFallidas consultarEntregasFallidas(
            LectorIncidenciasLocales locales,
            LectorDatosOperativos operacion,
            CatalogoMotivosFallo motivos) {
        return new ConsultarEntregasFallidas(locales, operacion, motivos, Clock.systemUTC());
    }
}
