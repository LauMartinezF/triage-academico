package co.edu.uniquindio.triage.service.impl;

import co.edu.uniquindio.triage.domain.enums.AccionHistorial;
import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import co.edu.uniquindio.triage.domain.model.HistorialSolicitud;
import co.edu.uniquindio.triage.domain.model.SolicitudAcademica;
import co.edu.uniquindio.triage.domain.model.SugerenciaIA;
import co.edu.uniquindio.triage.dto.request.ConfirmacionIARequest;
import co.edu.uniquindio.triage.dto.request.SugerenciaIARequest;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.exception.ReglaNegocioException;
import co.edu.uniquindio.triage.repository.SolicitudRepository;
import co.edu.uniquindio.triage.service.IAService;
import co.edu.uniquindio.triage.service.SolicitudService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Implementación fallback de IA que no requiere OpenAI.
 * Genera resúmenes y sugerencias basadas en reglas simples de texto.
 * Se activa cuando ia.provider=fallback en application.properties.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "ia.provider", havingValue = "fallback", matchIfMissing = true)
@RequiredArgsConstructor
@Transactional
public class IAServiceFallbackImpl implements IAService {

    private final SolicitudRepository solicitudRepository;
    private final SolicitudService solicitudService;

    @Override
    public Map<String, String> generarResumen(Long solicitudId) {
        log.info("[IA-Fallback] Generando resumen para solicitud: {}", solicitudId);

        SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", solicitudId));

        String resumen = String.format(
                "Solicitud #%d de tipo %s registrada el %s. " +
                "Estado actual: %s. Canal: %s. " +
                "Solicitante: %s. %s" +
                "Historial: %d acción(es) registrada(s).",
                solicitud.getId(),
                solicitud.getTipoSolicitud() != null ? solicitud.getTipoSolicitud() : "Sin clasificar",
                solicitud.getFechaRegistro().toLocalDate(),
                solicitud.getEstadoSolicitud(),
                solicitud.getCanalOrigen(),
                solicitud.getSolicitante().getNombre(),
                solicitud.getResponsable() != null
                        ? "Responsable: " + solicitud.getResponsable().getNombre() + ". "
                        : "Sin responsable asignado. ",
                solicitud.getHistoria().size()
        );

        // Persistir sugerencia IA como pendiente
        SugerenciaIA sugerenciaIA = SugerenciaIA.builder()
                .resumenGeneral(resumen)
                .pendiente(true)
                .build();
        solicitud.setSugerenciaIa(sugerenciaIA);
        solicitudRepository.save(solicitud);

        Map<String, String> resultado = new HashMap<>();
        resultado.put("resumenGeneral", resumen);
        return resultado;
    }

    @Override
    public Map<String, String> generarSugerencia(SugerenciaIARequest request) {
        log.info("[IA-Fallback] Generando sugerencia para descripción");

        String desc = request.getDescripcion().toLowerCase();

        TipoSolicitud tipo = inferirTipo(desc);
        TipoPrioridad prioridad = inferirPrioridad(desc);
        String justificacion = justificarPrioridad(prioridad, desc);

        Map<String, String> resultado = new HashMap<>();
        resultado.put("tipoSugerido", tipo.name());
        resultado.put("prioridadSugerida", prioridad.name());
        resultado.put("justificacionPrioridad", justificacion);
        return resultado;
    }

    @Override
    public SolicitudResponse confirmarSugerencia(Long solicitudId, ConfirmacionIARequest request) {
        log.info("[IA-Fallback] Confirmando sugerencia IA para solicitud: {}", solicitudId);

        SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", solicitudId));

        if (solicitud.getSugerenciaIa() == null || !Boolean.TRUE.equals(solicitud.getSugerenciaIa().getPendiente())) {
            throw new ReglaNegocioException("No existe sugerencia IA pendiente para esta solicitud.");
        }

        if (Boolean.TRUE.equals(request.getConfirmar())) {
            solicitud.getSugerenciaIa().confirmar();
        } else {
            solicitud.getSugerenciaIa().rechazar();
        }

        HistorialSolicitud historial = HistorialSolicitud.builder()
                .accion(AccionHistorial.CAMBIO_ESTADO)
                .observaciones(Boolean.TRUE.equals(request.getConfirmar())
                        ? "Sugerencia IA confirmada (" + request.getTipoSugerencia() + ")"
                        : "Sugerencia IA rechazada (" + request.getTipoSugerencia() + ")")
                .build();
        solicitud.agregarHistorial(historial);
        solicitudRepository.save(solicitud);

        return solicitudService.obtenerPorId(solicitudId);
    }

    // --- Lógica de inferencia por palabras clave ---

    private TipoSolicitud inferirTipo(String desc) {
        if (desc.contains("homolog") || desc.contains("equivalenc")) return TipoSolicitud.HOMOLOGACION;
        if (desc.contains("cancel") || desc.contains("retiro")) return TipoSolicitud.CANCELACION_ASIGNATURAS;
        if (desc.contains("cupo") || desc.contains("inscripci")) return TipoSolicitud.SOLICITUD_CUPO;
        if (desc.contains("registr") || desc.contains("matr")) return TipoSolicitud.REGISTRO_ASIGNATURAS;
        return TipoSolicitud.CONSULTA_ACADEMICA;
    }

    private TipoPrioridad inferirPrioridad(String desc) {
        if (desc.contains("urgente") || desc.contains("critico") || desc.contains("inmediato"))
            return TipoPrioridad.CRITICA;
        if (desc.contains("importante") || desc.contains("plazo") || desc.contains("vencimiento"))
            return TipoPrioridad.ALTA;
        if (desc.contains("pronto") || desc.contains("necesito"))
            return TipoPrioridad.MEDIA;
        return TipoPrioridad.BAJA;
    }

    private String justificarPrioridad(TipoPrioridad prioridad, String desc) {
        return switch (prioridad) {
            case CRITICA -> "La descripción indica urgencia crítica o inmediatez en la solicitud.";
            case ALTA    -> "Se detectan indicadores de plazos o importancia elevada.";
            case MEDIA   -> "La solicitud requiere atención en tiempo razonable.";
            case BAJA    -> "No se detectaron indicadores de urgencia. Prioridad estándar asignada.";
        };
    }
}
