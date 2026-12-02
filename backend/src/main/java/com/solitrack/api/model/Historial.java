package com.solitrack.api.model;

import jakarta.persistence.*;

// Trazabilidad: estado anterior y nuevo, quién lo hizo y cuándo
@Entity
@Table(name = "historial")
public class Historial {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long solicitudId;

    @Enumerated(EnumType.STRING)
    public EstadoSolicitud estadoAnterior;   // null cuando recién se crea

    @Enumerated(EnumType.STRING)
    public EstadoSolicitud estadoNuevo;

    public String accion;
    public String usuarioNombre;
    public String usuarioRol;
    public long fecha;
}
