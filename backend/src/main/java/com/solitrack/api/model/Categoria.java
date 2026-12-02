package com.solitrack.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

// En el JSON viaja la etiqueta, igual que en la app
public enum Categoria {
    DESARROLLO_WEB("Desarrollo web"),
    MANTENIMIENTO_WEB("Mantenimiento web"),
    INCIDENTE_TECNICO("Incidente técnico"),
    HOSTING("Hosting"),
    SOPORTE_CORREO("Soporte de correo"),
    MARKETING_DIGITAL("Marketing digital"),
    SOLICITUD_CAMBIO("Solicitud de cambio"),
    CONSULTA("Consulta"),
    ACCESO_CONFIGURACION("Acceso o configuración"),
    OTRO("Otro requerimiento");

    private final String etiqueta;

    Categoria(String etiqueta) { this.etiqueta = etiqueta; }

    @JsonValue
    public String etiqueta() { return etiqueta; }

    @JsonCreator
    public static Categoria desdeEtiqueta(String etiqueta) {
        for (Categoria valor : values()) {
            if (valor.etiqueta.equals(etiqueta)) return valor;
        }
        throw new IllegalArgumentException("Valor no válido: " + etiqueta);
    }
}
