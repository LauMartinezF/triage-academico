package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "solicitante_id", nullable = false)
    private Usuario solicitante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Usuario responsable;

    @Embedded
    private Prioridad prioridad;

    @Embedded
    private SugerenciaIA sugerenciaIa;

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("fechaHora ASC")
    @Builder.Default
    private List<HistorialSolicitud> historia = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (fechaRegistro == null) {
            fechaRegistro = LocalDateTime.now();
        }
        if (estadoSolicitud == null) {
            estadoSolicitud = EstadoSolicitud.REGISTRADA;
        }
    }

    public void clasificar(TipoSolicitud tipo, Usuario responsable, String observaciones) {
        validarResponsableOperacion(responsable);
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de solicitud es obligatorio para clasificar.");
        }
        if (this.estadoSolicitud != EstadoSolicitud.REGISTRADA) {
            throw new IllegalStateException(
                    "Solo se puede clasificar una solicitud en estado REGISTRADA. Estado actual: " + this.estadoSolicitud);
        }
        validarTransicion(EstadoSolicitud.CLASIFICADA);

        this.tipoSolicitud = tipo;
        this.responsable = responsable;
        this.estadoSolicitud = EstadoSolicitud.CLASIFICADA;
    }

    public void asignarResponsable(Usuario responsable) {
        validarResponsableOperacion(responsable);
        if (this.estadoSolicitud == EstadoSolicitud.CERRADA) {
            throw new IllegalStateException("No se puede asignar responsable a una solicitud cerrada.");
        }
        this.responsable = responsable;
    }

    public void asignarPrioridad(Prioridad prioridad) {
        validarPrioridadPermitida(prioridad);
        this.prioridad = prioridad;
    }

    public void asignarPrioridad(Prioridad prioridad, Usuario responsable) {
        validarResponsableOperacion(responsable);
        validarPrioridadPermitida(prioridad);
        this.prioridad = prioridad;
    }

    public void cambiarEstado(EstadoSolicitud nuevoEstado, Usuario responsable, String observaciones) {
        validarResponsableOperacion(responsable);
        validarTransicion(nuevoEstado);
        validarDatosRequeridosPara(nuevoEstado);

        if (nuevoEstado == EstadoSolicitud.CLASIFICADA && this.responsable == null) {
            this.responsable = responsable;
        }
        this.estadoSolicitud = nuevoEstado;
    }

    public boolean validarCierre() {
        return this.estadoSolicitud == EstadoSolicitud.ATENDIDA
                && this.responsable != null;
    }

    public void cerrar(String observaciones, Usuario responsable) {
        validarResponsableOperacion(responsable);
        if (!validarCierre()) {
            throw new IllegalStateException(
                    "No se cumplen las condiciones de cierre. La solicitud debe estar en estado ATENDIDA con responsable asignado.");
        }
        if (observaciones == null || observaciones.isBlank()) {
            throw new IllegalArgumentException("La observacion de cierre es obligatoria.");
        }
        this.estadoSolicitud = EstadoSolicitud.CERRADA;
    }

    public void agregarHistorial(HistorialSolicitud entrada) {
        if (entrada == null || entrada.getAccion() == null) {
            throw new IllegalArgumentException("La entrada de historial debe tener una accion definida.");
        }
        if (this.historia == null) {
            this.historia = new ArrayList<>();
        }
        entrada.setSolicitud(this);
        this.historia.add(entrada);
    }

    private void validarPrioridadPermitida(Prioridad prioridad) {
        if (this.estadoSolicitud == EstadoSolicitud.REGISTRADA
                || this.estadoSolicitud == EstadoSolicitud.CERRADA) {
            throw new IllegalStateException(
                    "No se puede asignar prioridad en estado: " + this.estadoSolicitud);
        }
        if (prioridad == null || !prioridad.esValida()) {
            throw new IllegalArgumentException("La prioridad debe tener tipo y justificacion definidos.");
        }
    }

    private void validarTransicion(EstadoSolicitud nuevoEstado) {
        if (nuevoEstado == null) {
            throw new IllegalArgumentException("El estado destino es obligatorio.");
        }

        boolean valida = switch (nuevoEstado) {
            case CLASIFICADA -> this.estadoSolicitud == EstadoSolicitud.REGISTRADA;
            case EN_ATENCION -> this.estadoSolicitud == EstadoSolicitud.CLASIFICADA;
            case ATENDIDA -> this.estadoSolicitud == EstadoSolicitud.EN_ATENCION;
            case CERRADA -> this.estadoSolicitud == EstadoSolicitud.ATENDIDA;
            default -> false;
        };

        if (!valida) {
            throw new IllegalStateException(
                    String.format("Transicion invalida: %s -> %s", this.estadoSolicitud, nuevoEstado));
        }
    }

    private void validarDatosRequeridosPara(EstadoSolicitud nuevoEstado) {
        if (nuevoEstado == EstadoSolicitud.CLASIFICADA && this.tipoSolicitud == null) {
            throw new IllegalStateException("La solicitud debe tener tipo definido para quedar CLASIFICADA.");
        }
        if ((nuevoEstado == EstadoSolicitud.EN_ATENCION
                || nuevoEstado == EstadoSolicitud.ATENDIDA
                || nuevoEstado == EstadoSolicitud.CERRADA)
                && this.responsable == null) {
            throw new IllegalStateException("La solicitud debe tener responsable asignado para avanzar.");
        }
    }

    private void validarResponsableOperacion(Usuario responsable) {
        if (responsable == null) {
            throw new IllegalArgumentException("El responsable de la operacion es obligatorio.");
        }
        if (responsable.getEstado() != EstadoUsuario.ACTIVO) {
            throw new IllegalStateException("El responsable debe estar activo.");
        }
        if (responsable.getRol() != Rol.GESTOR_SOLICITUDES
                && responsable.getRol() != Rol.ADMINISTRADOR) {
            throw new IllegalStateException("El responsable debe ser gestor de solicitudes o administrador.");
        }
    }
}