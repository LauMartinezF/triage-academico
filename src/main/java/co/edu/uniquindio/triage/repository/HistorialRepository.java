package co.edu.uniquindio.triage.repository;

import co.edu.uniquindio.triage.domain.model.HistorialSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HistorialRepository extends JpaRepository<HistorialSolicitud, Long> {

    @Query("SELECT h FROM HistorialSolicitud h " +
           "LEFT JOIN FETCH h.responsable " +
           "WHERE h.id = :id")
    Optional<HistorialSolicitud> findByIdConResponsable(@Param("id") Long id);
}
