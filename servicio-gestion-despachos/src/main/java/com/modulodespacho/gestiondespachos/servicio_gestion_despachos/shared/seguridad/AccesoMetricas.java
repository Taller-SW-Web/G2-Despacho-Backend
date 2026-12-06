package com.modulodespacho.gestiondespachos.servicio_gestion_despachos.shared.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Valida la credencial Basic del scraper de métricas. Sin clave configurada, /actuator/prometheus
 * queda cerrado.
 */
final class AccesoMetricas {

    private AccesoMetricas() {}

    static boolean autorizado(String cabecera, String usuario, String clave) {
        if (clave == null
                || clave.isBlank()
                || cabecera == null
                || !cabecera.regionMatches(true, 0, "Basic ", 0, 6)) return false;
        byte[] recibido;
        try {
            recibido = Base64.getDecoder().decode(cabecera.substring(6).trim());
        } catch (IllegalArgumentException error) {
            return false;
        }
        return MessageDigest.isEqual(
                (usuario + ":" + clave).getBytes(StandardCharsets.UTF_8), recibido);
    }
}
