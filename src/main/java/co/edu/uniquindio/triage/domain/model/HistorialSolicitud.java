package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.AccionHistorial;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Registra cada acción realizada sobre una SolicitudAcademica.
 * Forma el historial auditable del ciclo de vida de la solicitud.
 *
 * La relación con SolicitudAcademica usa FetchType.LAZY para evitar
 * queries innecesarias. Para romper la referencia circular en Jackson,
 * el DTO (HistorialSolicitudDTO) expone solicitudId en lugar del objeto completo.
 */
@Entity
@Table(name = "historial_solicitudes", indexes = {
        @Index(name = "idx_historial_solicitud", columnList = "solicitud_id"),
        @Index(name = "idx_historial_fecha", columnList = "fecha_hora")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HistorialSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "fecha_hora", nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    @Enumerated(EnumType.STRING)
    @Column(name = "accion", nullable = false, length = 30)
    private AccionHistorial accion;

    @Column(name = "observaciones", length = 1000)
    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Usuario responsable;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solicitud_id", nullable = false)
    private SolicitudAcademica solicitud;

    @PrePersist
    public void prePersist() {
        if (fechaHora == null) {
            fechaHora = LocalDateTime.now();
        }
    }
}
