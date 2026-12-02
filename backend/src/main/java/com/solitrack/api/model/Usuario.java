package com.solitrack.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "usuarios")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(unique = true, nullable = false)
    public String usuario;

    // Hash BCrypt; nunca sale en el JSON
    @JsonIgnore
    @Column(nullable = false)
    public String clave;

    @Column(nullable = false)
    public String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Rol rol;

    public Usuario() {}

    public Usuario(String usuario, String clave, String nombre, Rol rol) {
        this.usuario = usuario;
        this.clave = clave;
        this.nombre = nombre;
        this.rol = rol;
    }
}
