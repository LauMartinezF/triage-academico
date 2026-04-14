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
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Implementación de IA usando Spring AI + OpenAI (gpt-4o-mini).
 *
 * Se activa cuando ia.provider=openai en application.properties.
 * Si OpenAI falla por cualquier razón (timeout, rate limit, API key inválida),
 * delega automáticamente al IAServiceFallbackImpl para garantizar RF-11
 * (el sistema debe funcionar siempre, con o sin IA).
 *
 * ChatClient es la abstracción de Spring AI — se autoconfigura con
 * spring-ai-openai-spring-boot-starter cuando hay API key definida.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "ia.provider", havingValue = "openai")
@RequiredArgsConstructor
@Transactional
public class IAServiceOpenAIImpl implements IAService {

    private final ChatClient chatClient;
    private final SolicitudRepository solicitudRepository;
    private final SolicitudService solicitudService;
    private final IAServiceFallbackImpl fallback;

    // ─── Prompts ─────────────────────────────────────────────────────────────

    private static final String PROMPT_SUGERENCIA = """
            Eres un asistente académico del sistema de triage de la Universidad del Quindío.
            
            Tipos de solicitud posibles:
            REGISTRO_ASIGNATURAS, HOMOLOGACION, CANCELACION_ASIGNATURAS, SOLICITUD_CUPO, CONSULTA_ACADEMICA
            
            Prioridades posibles: BAJA, MEDIA, ALTA, CRITICA
            
            Analiza la siguiente descripción de solicitud académica y responde ÚNICAMENTE con JSON válido
            (sin markdown, sin texto adicional, sin comillas al inicio o al final):
            {"tipoSugerido":"NOMBRE","prioridadSugerida":"NOMBRE","justificacionPrioridad":"..."}
            
            Descripción: %s
            """;

    private static final String PROMPT_RESUMEN = """
            Eres un asistente académico. Genera un resumen ejecutivo en español de esta solicitud académica.
            Incluye: tipo de solicitud, estado actual, responsable asignado (si existe),
            prioridad (si existe) y puntos clave del historial de acciones.
            Sé conciso (máximo 5 líneas).
            
            Datos de la solicitud:
            %s
            """;

    // ─── Métodos públicos ─────────────────────────────────────────────────────

    @Override
    public Map<String, String> generarResumen(Long solicitudId) {
        log.info("[IA-OpenAI] Generando resumen para solicitud: {}", solicitudId);
        try {
            SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(solicitudId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", solicitudId));

            String datos = construirDatos(solicitud);
            String resumen = chatClient.prompt()
                    .user(String.format(PROMPT_RESUMEN, datos))
                    .call()
                    .content();

            // Persistir sugerencia como pendiente
            SugerenciaIA sugerenciaIA = SugerenciaIA.builder()
                    .resumenGeneral(resumen)
                    .pendiente(true)
                    .build();
            solicitud.setSugerenciaIa(sugerenciaIA);
            solicitudRepository.save(solicitud);

            Map<String, String> resultado = new HashMap<>();
            resultado.put("resumenGeneral", resumen);
            return resultado;

        } catch (RecursoNoEncontradoException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[IA-OpenAI] Falló, usando fallback para resumen: {}", e.getMessage());
            return fallback.generarResumen(solicitudId);
        }
    }

    @Override
    public Map<String, String> generarSugerencia(SugerenciaIARequest request) {
        log.info("[IA-OpenAI] Generando sugerencia de clasificación");
        try {
            String respuesta = chatClient.prompt()
                    .user(String.format(PROMPT_SUGERENCIA, request.getDescripcion()))
                    .call()
                    .content();

            return parsearSugerencia(respuesta);

        } catch (Exception e) {
            log.warn("[IA-OpenAI] Falló, usando fallback para sugerencia: {}", e.getMessage());
            return fallback.generarSugerencia(request);
        }
    }

    @Override
    public SolicitudResponse confirmarSugerencia(Long solicitudId, ConfirmacionIARequest request) {
        log.info("[IA-OpenAI] Confirmando sugerencia IA para solicitud: {}", solicitudId);

        SolicitudAcademica solicitud = solicitudRepository.findByIdConHistorial(solicitudId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Solicitud", solicitudId));

        if (solicitud.getSugerenciaIa() == null
                || !Boolean.TRUE.equals(solicitud.getSugerenciaIa().getPendiente())) {
            throw new ReglaNegocioException(
                    "No existe sugerencia IA pendiente para esta solicitud.");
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

    // ─── Auxiliares ───────────────────────────────────────────────────────────

    /**
     * Parsea la respuesta JSON de OpenAI extrayendo tipo, prioridad y justificación.
     * Si el parseo falla, delega al fallback.
     */
    private Map<String, String> parsearSugerencia(String respuesta) {
        try {
            String json = respuesta.trim()
                    .replaceAll("```json\\s*", "")
                    .replaceAll("```\\s*", "");

            String tipo       = extraerCampo(json, "tipoSugerido");
            String prioridad  = extraerCampo(json, "prioridadSugerida");
            String justif     = extraerCampo(json, "justificacionPrioridad");

            // Validar que los valores sean enums válidos
            TipoSolicitud tipoEnum;
            try { tipoEnum = TipoSolicitud.valueOf(tipo); }
            catch (Exception e) { tipoEnum = TipoSolicitud.CONSULTA_ACADEMICA; }

            TipoPrioridad prioridadEnum;
            try { prioridadEnum = TipoPrioridad.valueOf(prioridad); }
            catch (Exception e) { prioridadEnum = TipoPrioridad.MEDIA; }

            Map<String, String> resultado = new HashMap<>();
            resultado.put("tipoSugerido",          tipoEnum.name());
            resultado.put("prioridadSugerida",      prioridadEnum.name());
            resultado.put("justificacionPrioridad", justif != null ? justif : "Sugerencia generada por IA");
            return resultado;

        } catch (Exception e) {
            log.warn("[IA-OpenAI] Error parseando JSON de sugerencia: {}", e.getMessage());
            Map<String, String> resultado = new HashMap<>();
            resultado.put("tipoSugerido",          TipoSolicitud.CONSULTA_ACADEMICA.name());
            resultado.put("prioridadSugerida",      TipoPrioridad.MEDIA.name());
            resultado.put("justificacionPrioridad", "No se pudo interpretar la respuesta del modelo.");
            return resultado;
        }
    }

    /** Construye el texto con los datos de la solicitud para enviárselo al LLM. */
    private String construirDatos(SolicitudAcademica s) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID: ").append(s.getId()).append("\n");
        sb.append("Tipo: ").append(s.getTipoSolicitud()).append("\n");
        sb.append("Canal: ").append(s.getCanalOrigen()).append("\n");
        sb.append("Estado: ").append(s.getEstadoSolicitud()).append("\n");
        sb.append("Descripción: ").append(s.getDescripcion()).append("\n");
        sb.append("Fecha registro: ").append(s.getFechaRegistro()).append("\n");
        sb.append("Solicitante: ").append(s.getSolicitante().getNombre()).append("\n");

        if (s.getResponsable() != null)
            sb.append("Responsable: ").append(s.getResponsable().getNombre()).append("\n");

        if (s.getPrioridad() != null)
            sb.append("Prioridad: ").append(s.getPrioridad().getTipoPrioridad())
              .append(" — ").append(s.getPrioridad().getJustificacion()).append("\n");

        sb.append("\nHistorial de acciones:\n");
        for (HistorialSolicitud h : s.getHistoria()) {
            sb.append("- ").append(h.getFechaHora())
              .append(" | ").append(h.getAccion());
            if (h.getObservaciones() != null)
                sb.append(" | ").append(h.getObservaciones());
            sb.append("\n");
        }
        return sb.toString();
    }

    /** Extrae un campo string de un JSON simple sin usar librerías externas. */
    private String extraerCampo(String json, String campo) {
        try {
            int idx = json.indexOf("\"" + campo + "\"");
            if (idx == -1) return null;
            int colon = json.indexOf(":", idx);
            if (colon == -1) return null;
            String after = json.substring(colon + 1).trim();
            if (after.startsWith("\"")) {
                int end = after.indexOf("\"", 1);
                return end > 0 ? after.substring(1, end) : null;
            } else {
                int end = after.indexOf(",");
                if (end == -1) end = after.indexOf("}");
                return end > 0 ? after.substring(0, end).trim() : after.trim();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
