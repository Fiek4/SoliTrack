package com.solitrack.api.repository;

import com.solitrack.api.model.Historial;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistorialRepository extends JpaRepository<Historial, Long> {
    List<Historial> findBySolicitudIdOrderByFechaDescIdDesc(Long solicitudId);
    void deleteBySolicitudId(Long solicitudId);
}
