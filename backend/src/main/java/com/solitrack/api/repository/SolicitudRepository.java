package com.solitrack.api.repository;

import com.solitrack.api.model.EstadoSolicitud;
import com.solitrack.api.model.Prioridad;
import com.solitrack.api.model.Solicitud;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    List<Solicitud> findByClienteIdOrderByFechaCreacionDescIdDesc(Long clienteId);

    List<Solicitud> findByTecnicoIdOrderByFechaCreacionDescIdDesc(Long tecnicoId);

    // Un filtro null no se aplica
    @Query("""
        SELECT s FROM Solicitud s
        WHERE (:clienteId IS NULL OR s.clienteId = :clienteId)
          AND (:estado IS NULL OR s.estado = :estado)
          AND (:prioridad IS NULL OR s.prioridad = :prioridad)
          AND (:tecnicoId IS NULL OR s.tecnicoId = :tecnicoId)
        ORDER BY s.fechaCreacion DESC, s.id DESC
        """)
    List<Solicitud> filtrar(Long clienteId, EstadoSolicitud estado, Prioridad prioridad, Long tecnicoId);
}
