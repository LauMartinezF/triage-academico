package co.edu.uniquindio.triage.repository;

import co.edu.uniquindio.triage.domain.enums.EstadoSolicitud;
import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import co.edu.uniquindio.triage.domain.model.SolicitudAcademica;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SolicitudRepository extends JpaRepository<SolicitudAcademica, Long> {

    /**
     * Carga la solicitud con su historial en un solo JOIN FETCH
     * para evitar el problema N+1.
     */
    @Query("SELECT s FROM SolicitudAcademica s " +
           "LEFT JOIN FETCH s.historia h " +
           "LEFT JOIN FETCH h.responsable " +
           "WHERE s.id = :id")
    Optional<SolicitudAcademica> findByIdConHistorial(@Param("id") Long id);

    /**
     * Búsqueda con filtros opcionales. Los parámetros nulos se ignoran.
     */
    @Query("SELECT s FROM SolicitudAcademica s " +
           "WHERE (:estado IS NULL OR s.estadoSolicitud = :estado) " +
           "AND (:tipo IS NULL OR s.tipoSolicitud = :tipo) " +
           "AND (:prioridad IS NULL OR s.prioridad.tipoPrioridad = :prioridad) " +
           "AND (:responsableId IS NULL OR s.responsable.id = :responsableId) " +
           "AND (:solicitanteId IS NULL OR s.solicitante.id = :solicitanteId)")
    List<SolicitudAcademica> buscarConFiltros(
            @Param("estado") EstadoSolicitud estado,
            @Param("tipo") TipoSolicitud tipo,
            @Param("prioridad") TipoPrioridad prioridad,
            @Param("responsableId") Long responsableId,
            @Param("solicitanteId") Long solicitanteId);
}
