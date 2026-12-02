package com.solitrack.api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

// En el JSON viaja la etiqueta, igual que en la app
public enum Prioridad {
    BAJA("Baja"),
    MEDIA("Media"),
    ALTA("Alta");

    private final String etiqueta;

    Prioridad(String etiqueta) { this.etiqueta = etiqueta; }

    @JsonValue
    public String etiqueta() { return etiqueta; }

    @JsonCreator
    public static Prioridad desdeEtiqueta(String etiqueta) {
        for (Prioridad valor : values()) {
            if (valor.etiqueta.equals(etiqueta)) return valor;
        }
        throw new IllegalArgumentException("Valor no válido: " + etiqueta);
    }
}
