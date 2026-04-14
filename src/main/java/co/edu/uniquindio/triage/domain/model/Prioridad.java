package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

/**
 * Value Object que representa la prioridad de una solicitud.
 * Se persiste embebido dentro de la tabla solicitudes.
 * Incluye el método esValida() según lo indicado en el OpenAPI.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prioridad {

    @Enumerated(EnumType.STRING)
    @Column(name = "prioridad_tipo", length = 10)
    private TipoPrioridad tipoPrioridad;

    @Column(name = "prioridad_justificacion", length = 500)
    private String justificacion;

    /**
     * Valida que la prioridad tenga tipo y justificación definidos.
     *
     * @return true si la prioridad es válida
     */
    public boolean esValida() {
        return tipoPrioridad != null
                && justificacion != null
                && !justificacion.isBlank();
    }
}
