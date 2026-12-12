package com.modulodespacho.operacionreparto.servicio_operacion_reparto.flota.application;

import java.util.UUID;

/** Verifica la identidad global únicamente antes de crear una vinculación nueva. */
public interface ConsultaUsuarioSeguridad {
    void exigirActivo(UUID usuario);
}
