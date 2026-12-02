package com.solitrack.api.repository;

import com.solitrack.api.model.Comentario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComentarioRepository extends JpaRepository<Comentario, Long> {
    List<Comentario> findBySolicitudIdOrderByFechaAscIdAsc(Long solicitudId);
    void deleteBySolicitudId(Long solicitudId);
}
