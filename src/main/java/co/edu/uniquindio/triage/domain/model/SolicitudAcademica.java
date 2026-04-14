package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate Root del dominio: representa una solicitud académica.
 *
 * <p>Toda la lógica de negocio vive aquí (DDD). El servicio solo orquesta
 * (buscar, delegar al dominio, guardar). Incluye los métodos de dominio
 * indicados en el OpenAPI v1.1.0:</p>
 * <ul>
 *   <li>{@link #clasificar(TipoSolicitud, Usuario, String)}</li>
 *   <li>{@link #asignarResponsable(Usuario)}</li>
 *   <li>{@link #cambiarEstado(EstadoSolicitud, Usuario, String)}</li>
 *   <li>{@link #validarCierre()}</li>
 *   <li>{@link #cerrar(String, Usuario)}</li>
 * </ul>
 *
 * <p>[CORRECCIÓN #3 del OpenAPI] La prioridad y sugerenciaIA son Value Objects
 * embebidos (@Embedded), no entidades separadas.</p>
 *
 * <p>[CORRECCIÓN #1] El historial se expone como DTO para evitar la referencia
 * circular Jackson: SolicitudAcademica ↔ HistorialSolicitud.</p>
 */
@Entity
@Table(name = "solicitudes", indexes = {
        @Index(name = "idx_solicitud_estado", columnList = "estado_solicitud"),
        @Index(name = "idx_solicitud_tipo", columnList = "tipo_solicitud"),
        @Index(name = "idx_solicitud_solicitante", columnList = "solicitante_id"),
        @Index(name = "idx_solicitud_responsable", columnList = "responsable_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudAcademica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "descripcion", nullable = false, length = 2000)
    private String descripcion;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_solicitud", length = 40)
    private TipoSolicitud tipoSolicitud;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_origen", nullable = false, length = 20)
    private CanalOrigen canalOrigen;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_solicitud", nullable = false, length = 20)
    private EstadoSolicitud estadoSolicitud;

    // --- Relaciones ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solicitante_id", nullable = false)
    private Usuario solicitante;

    /**
     * Nullable en creación (estado REGISTRADA).
     * Se asigna en /clasificacion según el OpenAPI [CORRECCIÓN #2].
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Usuario responsable;

    // --- Value Objects embebidos ---

    @Embedded
    private Prioridad prioridad;

    @Embedded
    private SugerenciaIA sugerenciaIa;

    // --- Historial auditable ---

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("fechaHora ASC")
    @Builder.Default
    private List<HistorialSolicitud> historia = new ArrayList<>();

    // --- Callback JPA ---

    @PrePersist
    public void prePersist() {
        if (fechaRegistro == null) {
            fechaRegistro = LocalDateTime.now();
        }
        if (estadoSolicitud == null) {
            estadoSolicitud = EstadoSolicitud.REGISTRADA;
        }
    }

    // =====================================================================
    // MÉTODOS DE DOMINIO — Encapsulan las reglas de negocio (DDD)
    // =====================================================================

    /**
     * Clasifica la solicitud asignando tipo y responsable por primera vez.
     * Solo se permite en estado REGISTRADA.
     *
     * @param tipo          tipo de solicitud académica
     * @param responsable   gestor responsable (primer momento del ciclo de vida)
     * @param observaciones comentario opcional del clasificador
     * @throws IllegalStateException si el estado no es REGISTRADA
     */
    public void clasificar(TipoSolicitud tipo, Usuario responsable, String observaciones) {
        if (this.estadoSolicitud != EstadoSolicitud.REGISTRADA) {
            throw new IllegalStateException(
                    "Solo se puede clasificar una solicitud en estado REGISTRADA. Estado actual: " + this.estadoSolicitud);
        }
        this.tipoSolicitud = tipo;
        this.responsable = responsable;
        this.estadoSolicitud = EstadoSolicitud.CLASIFICADA;
    }

    /**
     * Asigna o reasigna el responsable de la solicitud.
     *
     * @param responsable usuario gestor a asignar
     * @throws IllegalStateException si la solicitud ya está CERRADA
     */
    public void asignarResponsable(Usuario responsable) {
        if (this.estadoSolicitud == EstadoSolicitud.CERRADA) {
            throw new IllegalStateException("No se puede asignar responsable a una solicitud cerrada.");
        }
        this.responsable = responsable;
    }

    /**
     * Asigna la prioridad de la solicitud.
     * Solo puede realizarse en estado CLASIFICADA o EN_ATENCION.
     *
     * @param prioridad value object con tipo y justificación
     * @throws IllegalStateException    si el estado no permite priorizar
     * @throws IllegalArgumentException si la prioridad no es válida
     */
    public void asignarPrioridad(Prioridad prioridad) {
        if (this.estadoSolicitud == EstadoSolicitud.REGISTRADA
                || this.estadoSolicitud == EstadoSolicitud.CERRADA) {
            throw new IllegalStateException(
                    "No se puede asignar prioridad en estado: " + this.estadoSolicitud);
        }
        if (prioridad == null || !prioridad.esValida()) {
            throw new IllegalArgumentException("La prioridad debe tener tipo y justificación definidos.");
        }
        this.prioridad = prioridad;
    }

    /**
     * Realiza una transición de estado validando las reglas del ciclo de vida.
     *
     * <p>Ciclo de vida válido:</p>
     * <pre>REGISTRADA → CLASIFICADA → EN_ATENCION → ATENDIDA → CERRADA</pre>
     *
     * @param nuevoEstado   estado destino
     * @param responsable   usuario que realiza el cambio
     * @param observaciones comentario opcional
     * @throws IllegalStateException si la transición no es válida
     */
    public void cambiarEstado(EstadoSolicitud nuevoEstado, Usuario responsable, String observaciones) {
        validarTransicion(nuevoEstado);
        this.estadoSolicitud = nuevoEstado;
    }

    /**
     * Valida si la solicitud cumple las condiciones para ser cerrada.
     * Debe estar en estado ATENDIDA y tener responsable asignado.
     *
     * @return true si puede cerrarse
     */
    public boolean validarCierre() {
        return this.estadoSolicitud == EstadoSolicitud.ATENDIDA
                && this.responsable != null;
    }

    /**
     * Cierra la solicitud registrando la observación de cierre.
     *
     * @param observaciones texto obligatorio de cierre
     * @param responsable   usuario que cierra
     * @throws IllegalStateException    si no se cumplen condiciones de cierre
     * @throws IllegalArgumentException si la observación está vacía
     */
    public void cerrar(String observaciones, Usuario responsable) {
        if (!validarCierre()) {
            throw new IllegalStateException(
                    "No se cumplen las condiciones de cierre. La solicitud debe estar en estado ATENDIDA con responsable asignado.");
        }
        if (observaciones == null || observaciones.isBlank()) {
            throw new IllegalArgumentException("La observación de cierre es obligatoria.");
        }
        this.estadoSolicitud = EstadoSolicitud.CERRADA;
    }

    /**
     * Agrega una entrada al historial auditable y establece la relación bidireccional.
     *
     * @param entrada registro de historial a agregar
     */
    public void agregarHistorial(HistorialSolicitud entrada) {
        entrada.setSolicitud(this);
        this.historia.add(entrada);
    }

    // --- Máquina de estados ---

    private void validarTransicion(EstadoSolicitud nuevoEstado) {
        boolean valida = switch (nuevoEstado) {
            case CLASIFICADA  -> this.estadoSolicitud == EstadoSolicitud.REGISTRADA;
            case EN_ATENCION  -> this.estadoSolicitud == EstadoSolicitud.CLASIFICADA;
            case ATENDIDA     -> this.estadoSolicitud == EstadoSolicitud.EN_ATENCION;
            case CERRADA      -> this.estadoSolicitud == EstadoSolicitud.ATENDIDA;
            default           -> false;
        };

        if (!valida) {
            throw new IllegalStateException(
                    String.format("Transición inválida: %s → %s", this.estadoSolicitud, nuevoEstado));
        }
    }
}
