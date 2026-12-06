package com.modulodespacho.operacionreparto.servicio_operacion_reparto.shared.seguridad;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

/** Normaliza la URL base de Seguridad (origen directo o pasarela APIM con prefijo) y su clave. */
public final class DestinoSeguridad {

    public static final String CABECERA_CLAVE_APIM = "Ocp-Apim-Subscription-Key";
    public static final String PREFIJO_POR_DEFECTO = "/api/v1";

    private final URI uriOrigen;
    private final String origen;
    private final String prefijoApi;
    private final String claveApim;

    private DestinoSeguridad(URI uriOrigen, String origen, String prefijoApi, String claveApim) {
        this.uriOrigen = uriOrigen;
        this.origen = origen;
        this.prefijoApi = prefijoApi;
        this.claveApim = claveApim;
    }

    public static DestinoSeguridad desde(String urlSeguridad, String claveApim) {
        Assert.hasText(
                urlSeguridad, "Configure SEGURIDAD_URL con la URL base del servicio de Seguridad");
        URI analizada = URI.create(urlSeguridad.trim());
        String esquema = analizada.getScheme();
        String host = analizada.getHost();
        String rutaCruda = analizada.getRawPath();
        Assert.isTrue(
                ("http".equalsIgnoreCase(esquema) || "https".equalsIgnoreCase(esquema))
                        && host != null
                        && analizada.getRawUserInfo() == null
                        && analizada.getRawQuery() == null
                        && analizada.getRawFragment() == null
                        && rutaValida(rutaCruda),
                "SEGURIDAD_URL debe ser una URL HTTP(S) válida, sin credenciales, parámetros ni fragmentos");
        String origenNormalizado =
                esquema.toLowerCase()
                        + "://"
                        + host
                        + (analizada.getPort() != -1 ? ":" + analizada.getPort() : "");
        String prefijo = normalizarPrefijo(rutaCruda);
        String clave = claveApim == null ? "" : claveApim.trim();
        return new DestinoSeguridad(
                URI.create(origenNormalizado), origenNormalizado, prefijo, clave);
    }

    private static boolean rutaValida(String rutaCruda) {
        if (rutaCruda == null || rutaCruda.isEmpty() || "/".equals(rutaCruda)) return true;
        if (rutaCruda.contains("//") || rutaCruda.contains("..")) return false;
        String sinBarrasFinales = rutaCruda.replaceAll("/+$", "");
        if (sinBarrasFinales.endsWith("/auth") || sinBarrasFinales.contains("/auth/")) return false;
        return rutaCruda.startsWith("/");
    }

    private static String normalizarPrefijo(String rutaCruda) {
        if (rutaCruda == null || rutaCruda.isEmpty() || "/".equals(rutaCruda)) {
            return PREFIJO_POR_DEFECTO;
        }
        String sinBarrasFinales = rutaCruda.replaceAll("/+$", "");
        return sinBarrasFinales.isEmpty() ? PREFIJO_POR_DEFECTO : sinBarrasFinales;
    }

    public String origen() {
        return origen;
    }

    public String prefijoApi() {
        return prefijoApi;
    }

    public String rutaOpenId() {
        return prefijoApi + "/auth/.well-known/openid-configuration";
    }

    public String rutaToken() {
        return prefijoApi + "/auth/token";
    }

    public String claveApim() {
        return claveApim;
    }

    public boolean tieneClaveApim() {
        return !claveApim.isEmpty();
    }

    public boolean mismoOrigen(URI otra) {
        if (otra == null || otra.getScheme() == null || otra.getHost() == null) return false;
        return uriOrigen.getScheme().equalsIgnoreCase(otra.getScheme())
                && uriOrigen.getHost().equalsIgnoreCase(otra.getHost())
                && puertoEfectivo(uriOrigen) == puertoEfectivo(otra);
    }

    public RestClient crearClienteRest(Duration conexion, Duration lectura) {
        JdkClientHttpRequestFactory peticiones =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .connectTimeout(conexion)
                                .followRedirects(HttpClient.Redirect.NEVER)
                                .build());
        peticiones.setReadTimeout(lectura);
        RestClient.Builder constructor =
                RestClient.builder().requestFactory(peticiones).baseUrl(origen);
        if (tieneClaveApim()) {
            constructor.defaultHeader(CABECERA_CLAVE_APIM, claveApim);
        }
        return constructor.build();
    }

    private static int puertoEfectivo(URI uri) {
        if (uri.getPort() != -1) return uri.getPort();
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    @Override
    public String toString() {
        return origen + prefijoApi + (tieneClaveApim() ? " (apim)" : "");
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) return true;
        if (!(otro instanceof DestinoSeguridad ese)) return false;
        return Objects.equals(origen, ese.origen)
                && Objects.equals(prefijoApi, ese.prefijoApi)
                && Objects.equals(claveApim, ese.claveApim);
    }

    @Override
    public int hashCode() {
        return Objects.hash(origen, prefijoApi, claveApim);
    }
}
