package co.edu.uniquindio.triage.service.impl;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import co.edu.uniquindio.triage.dto.request.*;
import co.edu.uniquindio.triage.dto.response.HistorialSolicitudDTO;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.repository.SolicitudRepository;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import co.edu.uniquindio.triage.service.SolicitudService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class SolicitudServiceImpl implements SolicitudService {

    private final SolicitudRepository solicitudRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    public SolicitudResponse crear(CrearSolicitudRequest request, Long solicitanteId) {
        log.info("Creando solicitud para usuario: {}", solicitanteId);

        Usuario solicitante = obtenerUsuario(solicitanteId);

        SolicitudAcademica solicitud = SolicitudAcademica.builder()
                .descripcion(request.getDescripcion())
                .tipoSolicitud(request.getTipoSolicitud())
                .canalOrigen(request.getCanalOrigen())
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(solicitante)
                .build();

        registrarHistorial(solicitud, AccionHistorial.CREACION, solicitante,
                "Solicitud registrada por " + solicitante.getNombre());

        solicitud = solicitudRepository.save(solicitud);
        log.info("Solicitud creada con ID: {}", solicitud.getId());
        return toResponse(solicitud, false);
    }

    @Override
    @Transactional(readOnly = true)
    public SolicitudResponse obtenerPorId(Long id) {
        SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", id));
        return toResponse(solicitud, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SolicitudResponse> listar(EstadoSolicitud estado, TipoSolicitud tipo,
                                          TipoPrioridad prioridad, Long responsableId, Long solicitanteId) {
        return solicitudRepository
                .buscarConFiltros(estado, tipo, prioridad, responsableId, solicitanteId)
                .stream()
                .map(s -> toResponse(s, false))
                .toList();
    }

    @Override
    public SolicitudResponse clasificar(Long id, ClasificarSolicitudRequest request) {
        log.info("Clasificando solicitud: {}", id);

        SolicitudAcademica solicitud = obtenerSolicitudConHistorial(id);
        Usuario responsable = obtenerUsuario(request.getIdResponsable());

        solicitud.clasificar(request.getTipoSolicitud(), responsable, request.getObservaciones());

        registrarHistorial(solicitud, AccionHistorial.CLASIFICACION, responsable,
                tieneTexto(request.getObservaciones())
                        ? request.getObservaciones()
                        : "Clasificada como " + request.getTipoSolicitud()
                        + " y asignada a " + responsable.getNombre());

        solicitud = solicitudRepository.save(solicitud);
        return toResponse(solicitud, true);
    }

    @Override
    public SolicitudResponse asignarPrioridad(Long id, AsignarPrioridadRequest request) {
        log.info("Asignando prioridad a solicitud: {}", id);

        SolicitudAcademica solicitud = obtenerSolicitudConHistorial(id);
        Usuario responsable = obtenerUsuario(request.getIdResponsable());

        Prioridad prioridad = Prioridad.calcular(
                solicitud.getTipoSolicitud(),
                request.getImpacto(),
                request.getFechaLimite(),
                request.getTipoPrioridad(),
                request.getJustificacion());

        solicitud.asignarPrioridad(prioridad, responsable);

        registrarHistorial(solicitud, AccionHistorial.PRIORIZACION, responsable,
                tieneTexto(request.getObservaciones())
                        ? request.getObservaciones()
                        : String.format("Prioridad %s asignada. %s",
                        prioridad.getTipoPrioridad(), prioridad.getJustificacion()));

        solicitud = solicitudRepository.save(solicitud);
        return toResponse(solicitud, true);
    }

    @Override
    public SolicitudResponse cambiarEstado(Long id, CambiarEstadoRequest request) {
        log.info("Cambiando estado de solicitud {} a {}", id, request.getEstadoSolicitud());

        SolicitudAcademica solicitud = obtenerSolicitudConHistorial(id);
        Usuario responsable = obtenerUsuario(request.getIdResponsable());

        EstadoSolicitud estadoAnterior = solicitud.getEstadoSolicitud();
        solicitud.cambiarEstado(request.getEstadoSolicitud(), responsable, request.getObservaciones());

        registrarHistorial(solicitud, AccionHistorial.CAMBIO_ESTADO, responsable,
                tieneTexto(request.getObservaciones())
                        ? request.getObservaciones()
                        : "Estado cambiado de " + estadoAnterior + " a " + request.getEstadoSolicitud());

        solicitud = solicitudRepository.save(solicitud);
        return toResponse(solicitud, true);
    }

    @Override
    public SolicitudResponse cerrar(Long id, CerrarSolicitudRequest request) {
        log.info("Cerrando solicitud: {}", id);

        SolicitudAcademica solicitud = obtenerSolicitudConHistorial(id);
        Usuario responsable = obtenerUsuario(request.getIdResponsable());

        solicitud.cerrar(request.getObservaciones(), responsable);

        registrarHistorial(solicitud, AccionHistorial.CIERRE, responsable, request.getObservaciones());

        solicitud = solicitudRepository.save(solicitud);
        return toResponse(solicitud, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistorialSolicitudDTO> obtenerHistorial(Long id) {
        SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", id));
        return solicitud.getHistoria().stream().map(this::toHistorialDTO).toList();
    }

    private SolicitudAcademica obtenerSolicitudConHistorial(Long id) {
        return solicitudRepository.findByIdConHistorial(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", id));
    }

    private Usuario obtenerUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    private void registrarHistorial(SolicitudAcademica solicitud, AccionHistorial accion,
                                    Usuario responsable, String observaciones) {
        HistorialSolicitud historial = HistorialSolicitud.builder()
                .accion(accion)
                .responsable(responsable)
                .observaciones(observaciones)
                .build();
        solicitud.agregarHistorial(historial);
    }

    private boolean tieneTexto(String valor) {
        return valor != null && !valor.isBlank();
    }

    private SolicitudResponse toResponse(SolicitudAcademica s, boolean conHistorial) {
        SolicitudResponse.SolicitudResponseBuilder builder = SolicitudResponse.builder()
                .id(s.getId())
                .descripcion(s.getDescripcion())
                .fechaRegistro(s.getFechaRegistro())
                .tipoSolicitud(s.getTipoSolicitud())
                .canalOrigen(s.getCanalOrigen())
                .estadoSolicitud(s.getEstadoSolicitud())
                .solicitanteId(s.getSolicitante().getId())
                .solicitanteNombre(s.getSolicitante().getNombre())
                .responsableId(s.getResponsable() != null ? s.getResponsable().getId() : null)
                .responsableNombre(s.getResponsable() != null ? s.getResponsable().getNombre() : null)
                .historia(conHistorial
                        ? s.getHistoria().stream().map(this::toHistorialDTO).toList()
                        : Collections.emptyList());

        if (s.getPrioridad() != null) {
            builder.tipoPrioridad(s.getPrioridad().getTipoPrioridad())
                    .justificacionPrioridad(s.getPrioridad().getJustificacion())
                    .impactoPrioridad(s.getPrioridad().getImpacto())
                    .fechaLimitePrioridad(s.getPrioridad().getFechaLimite())
                    .prioridadAutomatica(s.getPrioridad().getAutomatica());
        }

        if (s.getSugerenciaIa() != null) {
            builder.iaTipoSugerido(s.getSugerenciaIa().getTipoSugerido())
                    .iaPrioridadSugerida(s.getSugerenciaIa().getPrioridadSugerida())
                    .iaResumenGeneral(s.getSugerenciaIa().getResumenGeneral())
                    .iaPendiente(s.getSugerenciaIa().getPendiente());
        }

        return builder.build();
    }

    private HistorialSolicitudDTO toHistorialDTO(HistorialSolicitud h) {
        return HistorialSolicitudDTO.builder()
                .id(h.getId())
                .fechaHora(h.getFechaHora())
                .accion(h.getAccion())
                .observaciones(h.getObservaciones())
                .solicitudId(h.getSolicitud().getId())
                .responsableId(h.getResponsable() != null ? h.getResponsable().getId() : null)
                .responsableNombre(h.getResponsable() != null ? h.getResponsable().getNombre() : null)
                .build();
    }
}