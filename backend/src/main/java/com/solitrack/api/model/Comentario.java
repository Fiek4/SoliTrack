package com.solitrack.api.model;

import jakarta.persistence.*;

// Avances y comentarios. interno = true -> el cliente no lo ve
@Entity
@Table(name = "comentarios")
public class Comentario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long solicitudId;
    public String autorNombre;
    public String autorRol;

    @Column(length = 2000)
    public String texto;

    public boolean interno;
    public String evidenciaUri;
    public long fecha;
}
