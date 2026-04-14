package co.edu.uniquindio.triage.dto.response;

import co.edu.uniquindio.triage.domain.enums.AccionHistorial;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * DTO del historial de solicitud.
 * [CORRECCIÓN #1 OpenAPI] Expone solicitudId (Long) en lugar del objeto
 * SolicitudAcademica completo, rompiendo el ciclo de serialización Jackson
 * que causaría StackOverflowError.
 */
@Getter
@Builder
public class HistorialSolicitudDTO {
    private Long id;
    private LocalDateTime fechaHora;
    private AccionHistorial accion;
    private String observaciones;
    private Long solicitudId;
    private Long responsableId;
    private String responsableNombre;
}
