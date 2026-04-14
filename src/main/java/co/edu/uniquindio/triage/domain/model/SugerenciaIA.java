package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

/**
 * Value Object que almacena la sugerencia generada por IA.
 * Se persiste embebido dentro de la tabla solicitudes.
 * Tiene estado pendiente hasta que el gestor la confirme o rechace.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SugerenciaIA {

    @Enumerated(EnumType.STRING)
    @Column(name = "ia_tipo_sugerido", length = 40)
    private TipoSolicitud tipoSugerido;

    @Enumerated(EnumType.STRING)
    @Column(name = "ia_prioridad_sugerida", length = 10)
    private TipoPrioridad prioridadSugerida;

    @Column(name = "ia_resumen_general", length = 2000)
    private String resumenGeneral;

    /** true = pendiente de confirmación, false = ya procesada */
    @Column(name = "ia_pendiente")
    private Boolean pendiente;

    /** Marca la sugerencia como confirmada y aplicada. */
    public void confirmar() {
        this.pendiente = false;
    }

    /** Marca la sugerencia como rechazada. */
    public void rechazar() {
        this.pendiente = false;
    }
}
