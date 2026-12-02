package com.solitrack.api.repository;

import com.solitrack.api.model.Rol;
import com.solitrack.api.model.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByUsuario(String usuario);
    List<Usuario> findByRol(Rol rol);
}
