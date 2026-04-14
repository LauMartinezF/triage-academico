package co.edu.uniquindio.triage.controller;

import co.edu.uniquindio.triage.domain.enums.EstadoSolicitud;
import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import co.edu.uniquindio.triage.dto.request.*;
import co.edu.uniquindio.triage.dto.response.HistorialSolicitudDTO;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.service.IAService;
import co.edu.uniquindio.triage.service.SolicitudService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/solicitudes")
@RequiredArgsConstructor
@Tag(name = "Solicitudes", description = "Operaciones principales de registro y consulta de solicitudes académicas")
@SecurityRequirement(name = "bearerAuth")
public class SolicitudController {

    private final SolicitudService solicitudService;
    private final IAService iaService;

    // ─── CRUD base ──────────────────────────────────────────────────────────

    /**
     * [CORRECCIÓN #2] El idSolicitante se extrae del JWT, no del body.
     */
    @PostMapping
    @Operation(summary = "Registrar nueva solicitud académica")
    public ResponseEntity<SolicitudResponse> crear(
            @Valid @RequestBody CrearSolicitudRequest request,
            Authentication auth) {
        Long solicitanteId = (Long) auth.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(solicitudService.crear(request, solicitanteId));
    }

    @GetMapping
    @Operation(summary = "Consultar solicitudes con filtros opcionales")
    public ResponseEntity<List<SolicitudResponse>> listar(
            @RequestParam(required = false) EstadoSolicitud estadoSolicitud,
            @RequestParam(required = false) TipoSolicitud tipoSolicitud,
            @RequestParam(required = false) TipoPrioridad prioridad,
            @RequestParam(required = false) Long idResponsable,
            @RequestParam(required = false) Long idSolicitante) {
        return ResponseEntity.ok(
                solicitudService.listar(estadoSolicitud, tipoSolicitud, prioridad, idResponsable, idSolicitante));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener solicitud por ID")
    public ResponseEntity<SolicitudResponse> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(solicitudService.obtenerPorId(id));
    }

    // ─── Ciclo de vida ───────────────────────────────────────────────────────

    @PatchMapping("/{id}/clasificacion")
    @Operation(summary = "Clasificar solicitud y asignar responsable")
    public ResponseEntity<SolicitudResponse> clasificar(
            @PathVariable Long id,
            @Valid @RequestBody ClasificarSolicitudRequest request) {
        return ResponseEntity.ok(solicitudService.clasificar(id, request));
    }

    @PutMapping("/{id}/prioridad")
    @Operation(summary = "Asignar prioridad a la solicitud")
    public ResponseEntity<SolicitudResponse> asignarPrioridad(
            @PathVariable Long id,
            @Valid @RequestBody AsignarPrioridadRequest request) {
        return ResponseEntity.ok(solicitudService.asignarPrioridad(id, request));
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado de la solicitud")
    public ResponseEntity<SolicitudResponse> cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoRequest request) {
        return ResponseEntity.ok(solicitudService.cambiarEstado(id, request));
    }

    @PostMapping("/{id}/cierre")
    @Operation(summary = "Cerrar solicitud (debe estar en estado ATENDIDA)")
    public ResponseEntity<SolicitudResponse> cerrar(
            @PathVariable Long id,
            @Valid @RequestBody CerrarSolicitudRequest request) {
        return ResponseEntity.ok(solicitudService.cerrar(id, request));
    }

    // ─── Historial ───────────────────────────────────────────────────────────

    @GetMapping("/{id}/historial")
    @Operation(summary = "Consultar historial de la solicitud")
    @Tag(name = "Historial")
    public ResponseEntity<List<HistorialSolicitudDTO>> obtenerHistorial(@PathVariable Long id) {
        return ResponseEntity.ok(solicitudService.obtenerHistorial(id));
    }

    // ─── IA ─────────────────────────────────────────────────────────────────

    @PostMapping("/{id}/ia/resumen")
    @Operation(summary = "Generar resumen de solicitud mediante IA")
    public ResponseEntity<Map<String, String>> generarResumen(@PathVariable Long id) {
        return ResponseEntity.ok(iaService.generarResumen(id));
    }

    @PostMapping("/ia/sugerencia")
    @Operation(summary = "Sugerir clasificación y prioridad mediante IA")
    public ResponseEntity<Map<String, String>> generarSugerencia(
            @Valid @RequestBody SugerenciaIARequest request) {
        return ResponseEntity.ok(iaService.generarSugerencia(request));
    }

    @PatchMapping("/{id}/ia/confirmacion")
    @Operation(summary = "Confirmar o rechazar sugerencia IA")
    public ResponseEntity<SolicitudResponse> confirmarSugerencia(
            @PathVariable Long id,
            @Valid @RequestBody ConfirmacionIARequest request) {
        return ResponseEntity.ok(iaService.confirmarSugerencia(id, request));
    }
}
