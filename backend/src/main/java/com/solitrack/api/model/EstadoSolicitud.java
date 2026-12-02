package com.solitrack.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

// En el JSON viaja la etiqueta, igual que en la app
public enum EstadoSolicitud {
    RECIBIDA("Recibida"),
    EN_REVISION("En revisión"),
    PENDIENTE_INFORMACION("Pendiente de información"),
    ASIGNADA("Asignada"),
    EN_PROCESO("En proceso"),
    RESUELTA("Resuelta"),
    CERRADA("Cerrada"),
    CANCELADA("Cancelada");

    private final String etiqueta;

    EstadoSolicitud(String etiqueta) { this.etiqueta = etiqueta; }

    @JsonValue
    public String etiqueta() { return etiqueta; }

    @JsonCreator
    public static EstadoSolicitud desdeEtiqueta(String etiqueta) {
        for (EstadoSolicitud valor : values()) {
            if (valor.etiqueta.equals(etiqueta)) return valor;
        }
        throw new IllegalArgumentException("Valor no válido: " + etiqueta);
    }
}
