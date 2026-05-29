package co.edu.uniquindio.triage.dto.response;

import co.edu.uniquindio.triage.domain.enums.*;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
public class SolicitudResponse {
    private Long id;
    private String descripcion;
    private LocalDateTime fechaRegistro;
    private TipoSolicitud tipoSolicitud;
    private CanalOrigen canalOrigen;
    private EstadoSolicitud estadoSolicitud;

    // Solicitante
    private Long solicitanteId;
    private String solicitanteNombre;

    // Responsable (nullable en creación)
    private Long responsableId;
    private String responsableNombre;

    // Prioridad (nullable)
    private TipoPrioridad tipoPrioridad;
    private String justificacionPrioridad;
    private Integer impactoPrioridad;
    private LocalDate fechaLimitePrioridad;
    private Boolean prioridadAutomatica;

    // Sugerencia IA (nullable)
    private TipoSolicitud iaTipoSugerido;
    private TipoPrioridad iaPrioridadSugerida;
    private String iaResumenGeneral;
    private Boolean iaPendiente;

    // Historial como DTO (Corrección #1)
    private List<HistorialSolicitudDTO> historia;
}
