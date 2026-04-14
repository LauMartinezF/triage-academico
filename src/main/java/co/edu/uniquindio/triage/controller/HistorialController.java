package co.edu.uniquindio.triage.controller;

import co.edu.uniquindio.triage.dto.response.HistorialSolicitudDTO;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.repository.HistorialRepository;
import co.edu.uniquindio.triage.domain.enums.AccionHistorial;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/historial")
@RequiredArgsConstructor
@Tag(name = "Historial", description = "Consulta del historial auditable de acciones sobre solicitudes")
@SecurityRequirement(name = "bearerAuth")
public class HistorialController {

    private final HistorialRepository historialRepository;

    @GetMapping("/{id}")
    @Operation(summary = "Obtener entrada de historial por ID")
    public ResponseEntity<HistorialSolicitudDTO> obtenerPorId(@PathVariable Long id) {
        return historialRepository.findByIdConResponsable(id)
                .map(h -> HistorialSolicitudDTO.builder()
                        .id(h.getId())
                        .fechaHora(h.getFechaHora())
                        .accion(h.getAccion())
                        .observaciones(h.getObservaciones())
                        .solicitudId(h.getSolicitud().getId())
                        .responsableId(h.getResponsable() != null ? h.getResponsable().getId() : null)
                        .responsableNombre(h.getResponsable() != null ? h.getResponsable().getNombre() : null)
                        .build())
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new RecursoNoEncontradoException("Historial", id));
    }
}
