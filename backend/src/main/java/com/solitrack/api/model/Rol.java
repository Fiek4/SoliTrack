package com.solitrack.api.model;

// Mismos perfiles que la app (data/model/Rol.kt)
public enum Rol {
    CLIENTE("Cliente"),
    ADMINISTRADOR("Administrador"),
    TECNICO("Técnico");

    public final String etiqueta;

    Rol(String etiqueta) { this.etiqueta = etiqueta; }
}
