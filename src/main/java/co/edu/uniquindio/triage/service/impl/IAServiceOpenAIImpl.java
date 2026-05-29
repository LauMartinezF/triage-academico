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
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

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
    private final ObjectMapper objectMapper;

    private static final String PROMPT_SUGERENCIA = """
            Eres un asistente academico del sistema de triage de la Universidad del Quindio.

            Tipos de solicitud posibles:
            REGISTRO_ASIGNATURAS, HOMOLOGACION, CANCELACION_ASIGNATURAS, SOLICITUD_CUPO, CONSULTA_ACADEMICA

            Prioridades posibles: BAJA, MEDIA, ALTA, CRITICA

            Analiza la siguiente descripcion de solicitud academica y responde UNICAMENTE con JSON valido
            (sin markdown, sin texto adicional, sin comillas al inicio o al final):
            {"tipoSugerido":"NOMBRE","prioridadSugerida":"NOMBRE","justificacionPrioridad":"..."}

            Descripcion: %s
            """;

    private static final String PROMPT_RESUMEN = """
            Eres un asistente academico. Genera un resumen ejecutivo en espanol de esta solicitud academica.
            Incluye: tipo de solicitud, estado actual, responsable asignado (si existe),
            prioridad (si existe) y puntos clave del historial de acciones.
            Se conciso (maximo 5 lineas).

            Datos de la solicitud:
            %s
            """;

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

            if (resumen == null || resumen.isBlank()) {
                throw new IllegalStateException("OpenAI no retorno resumen");
            }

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
            log.warn("[IA-OpenAI] Fallo, usando fallback para resumen: {}", e.getMessage());
            return fallback.generarResumen(solicitudId);
        }
    }

    @Override
    public Map<String, String> generarSugerencia(SugerenciaIARequest request) {
        log.info("[IA-OpenAI] Generando sugerencia de clasificacion");
        try {
            String respuesta = chatClient.prompt()
                    .user(String.format(PROMPT_SUGERENCIA, request.getDescripcion()))
                    .call()
                    .content();

            return parsearSugerencia(respuesta, request);

        } catch (Exception e) {
            log.warn("[IA-OpenAI] Fallo, usando fallback para sugerencia: {}", e.getMessage());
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

    private Map<String, String> parsearSugerencia(String respuesta, SugerenciaIARequest request) {
        try {
            if (respuesta == null || respuesta.isBlank()) {
                throw new IllegalArgumentException("Respuesta vacia del modelo");
            }

            Map<String, Object> json = objectMapper.readValue(
                    limpiarJson(respuesta), new TypeReference<>() {});

            TipoSolicitud tipoEnum = TipoSolicitud.valueOf(campoObligatorio(json, "tipoSugerido"));
            TipoPrioridad prioridadEnum = TipoPrioridad.valueOf(campoObligatorio(json, "prioridadSugerida"));
            String justificacion = campoObligatorio(json, "justificacionPrioridad");

            Map<String, String> resultado = new HashMap<>();
            resultado.put("tipoSugerido", tipoEnum.name());
            resultado.put("prioridadSugerida", prioridadEnum.name());
            resultado.put("justificacionPrioridad", justificacion);
            return resultado;
        } catch (Exception e) {
            log.warn("[IA-OpenAI] Respuesta no interpretable, usando fallback para sugerencia: {}", e.getMessage());
            return fallback.generarSugerencia(request);
        }
    }

    private String construirDatos(SolicitudAcademica s) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID: ").append(s.getId()).append("\n");
        sb.append("Tipo: ").append(s.getTipoSolicitud()).append("\n");
        sb.append("Canal: ").append(s.getCanalOrigen()).append("\n");
        sb.append("Estado: ").append(s.getEstadoSolicitud()).append("\n");
        sb.append("Descripcion: ").append(s.getDescripcion()).append("\n");
        sb.append("Fecha registro: ").append(s.getFechaRegistro()).append("\n");
        sb.append("Solicitante: ").append(s.getSolicitante().getNombre()).append("\n");

        if (s.getResponsable() != null) {
            sb.append("Responsable: ").append(s.getResponsable().getNombre()).append("\n");
        }

        if (s.getPrioridad() != null) {
            sb.append("Prioridad: ").append(s.getPrioridad().getTipoPrioridad())
                    .append(" - ").append(s.getPrioridad().getJustificacion()).append("\n");
        }

        sb.append("\nHistorial de acciones:\n");
        for (HistorialSolicitud h : s.getHistoria()) {
            sb.append("- ").append(h.getFechaHora())
                    .append(" | ").append(h.getAccion());
            if (h.getObservaciones() != null) {
                sb.append(" | ").append(h.getObservaciones());
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private String limpiarJson(String respuesta) {
        return respuesta.trim()
                .replaceAll("^```json\\s*", "")
                .replaceAll("^```\\s*", "")
                .replaceAll("\\s*```$", "")
                .trim();
    }

    private String campoObligatorio(Map<String, Object> json, String campo) {
        Object valor = json.get(campo);
        if (valor == null || valor.toString().isBlank()) {
            throw new IllegalArgumentException("Campo faltante en respuesta IA: " + campo);
        }
        return valor.toString().trim();
    }
}