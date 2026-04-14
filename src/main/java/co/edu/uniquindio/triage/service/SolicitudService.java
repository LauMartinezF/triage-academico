package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.domain.enums.EstadoSolicitud;
import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import co.edu.uniquindio.triage.dto.request.*;
import co.edu.uniquindio.triage.dto.response.HistorialSolicitudDTO;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;

import java.util.List;

public interface SolicitudService {
    SolicitudResponse crear(CrearSolicitudRequest request, Long solicitanteId);
    SolicitudResponse obtenerPorId(Long id);
    List<SolicitudResponse> listar(EstadoSolicitud estado, TipoSolicitud tipo,
                                   TipoPrioridad prioridad, Long responsableId, Long solicitanteId);
    SolicitudResponse clasificar(Long id, ClasificarSolicitudRequest request);
    SolicitudResponse asignarPrioridad(Long id, AsignarPrioridadRequest request);
    SolicitudResponse cambiarEstado(Long id, CambiarEstadoRequest request);
    SolicitudResponse cerrar(Long id, CerrarSolicitudRequest request);
    List<HistorialSolicitudDTO> obtenerHistorial(Long id);
}
