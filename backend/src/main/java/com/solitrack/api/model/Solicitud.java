package com.solitrack.api.model;

import jakarta.persistence.*;

// Mismos campos que SolicitudEntity de la app
@Entity
@Table(name = "solicitudes")
public class Solicitud {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String codigo;
    public String titulo;

    @Column(length = 2000)
    public String descripcion;

    @Enumerated(EnumType.STRING)
    public Categoria categoria;

    public String servicio;
    public String evidenciaUri;

    @Enumerated(EnumType.STRING)
    public EstadoSolicitud estado = EstadoSolicitud.RECIBIDA;

    public Long clienteId;
    public Long tecnicoId;

    @Enumerated(EnumType.STRING)
    public Prioridad prioridad;

    public long fechaCreacion;
    public long fechaActualizacion;
}
