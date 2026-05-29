package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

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

    @Column(name = "prioridad_impacto")
    private Integer impacto;

    @Column(name = "prioridad_fecha_limite")
    private LocalDate fechaLimite;

    @Column(name = "prioridad_automatica")
    private Boolean automatica;

    public static Prioridad calcular(TipoSolicitud tipoSolicitud, Integer impacto,
                                     LocalDate fechaLimite, TipoPrioridad prioridadManual,
                                     String justificacionManual) {
        int impactoNormalizado = normalizarImpacto(
                impacto != null ? impacto : impactoBasePorTipo(tipoSolicitud));
        TipoPrioridad prioridadCalculada = calcularTipo(tipoSolicitud, impactoNormalizado, fechaLimite);
        TipoPrioridad prioridadFinal = mayorPrioridad(prioridadManual, prioridadCalculada);

        return Prioridad.builder()
                .tipoPrioridad(prioridadFinal)
                .justificacion(construirJustificacion(
                        tipoSolicitud, impactoNormalizado, fechaLimite,
                        prioridadCalculada, prioridadManual, justificacionManual))
                .impacto(impactoNormalizado)
                .fechaLimite(fechaLimite)
                .automatica(true)
                .build();
    }

    public static TipoPrioridad calcularTipo(TipoSolicitud tipoSolicitud, Integer impacto, LocalDate fechaLimite) {
        int puntaje = puntajeTipo(tipoSolicitud)
                + normalizarImpacto(impacto)
                + puntajeFecha(fechaLimite);

        if (puntaje >= 10) {
            return TipoPrioridad.CRITICA;
        }
        if (puntaje >= 8) {
            return TipoPrioridad.ALTA;
        }
        if (puntaje >= 5) {
            return TipoPrioridad.MEDIA;
        }
        return TipoPrioridad.BAJA;
    }

    /**
     * Valida que la prioridad tenga tipo y justificación definidos.
     *
     * @return true si la prioridad es válida
     */
    public boolean esValida() {
        return tipoPrioridad != null
                && justificacion != null
                && !justificacion.isBlank()
                && (impacto == null || (impacto >= 1 && impacto <= 5));
    }

    private static int impactoBasePorTipo(TipoSolicitud tipoSolicitud) {
        if (tipoSolicitud == null) {
            return 2;
        }
        return switch (tipoSolicitud) {
            case CANCELACION_ASIGNATURAS, SOLICITUD_CUPO -> 4;
            case REGISTRO_ASIGNATURAS -> 3;
            case HOMOLOGACION -> 2;
            case CONSULTA_ACADEMICA -> 1;
        };
    }

    private static int puntajeTipo(TipoSolicitud tipoSolicitud) {
        if (tipoSolicitud == null) {
            return 1;
        }
        return switch (tipoSolicitud) {
            case CANCELACION_ASIGNATURAS, SOLICITUD_CUPO -> 4;
            case REGISTRO_ASIGNATURAS -> 3;
            case HOMOLOGACION -> 2;
            case CONSULTA_ACADEMICA -> 1;
        };
    }

    private static int puntajeFecha(LocalDate fechaLimite) {
        if (fechaLimite == null) {
            return 0;
        }
        long dias = ChronoUnit.DAYS.between(LocalDate.now(), fechaLimite);
        if (dias <= 1) {
            return 4;
        }
        if (dias <= 3) {
            return 3;
        }
        if (dias <= 7) {
            return 2;
        }
        if (dias <= 15) {
            return 1;
        }
        return 0;
    }

    private static int normalizarImpacto(Integer impacto) {
        if (impacto == null) {
            return 2;
        }
        return Math.max(1, Math.min(5, impacto));
    }

    private static TipoPrioridad mayorPrioridad(TipoPrioridad manual, TipoPrioridad calculada) {
        if (manual == null) {
            return calculada;
        }
        if (calculada == null) {
            return manual;
        }
        return manual.ordinal() > calculada.ordinal() ? manual : calculada;
    }

    private static String construirJustificacion(TipoSolicitud tipoSolicitud, int impacto,
                                                 LocalDate fechaLimite, TipoPrioridad prioridadCalculada,
                                                 TipoPrioridad prioridadManual, String justificacionManual) {
        String base = String.format(
                "Reglas automaticas: tipo=%s, impacto=%d, fechaLimite=%s, prioridadCalculada=%s.",
                tipoSolicitud != null ? tipoSolicitud : "SIN_TIPO",
                impacto,
                fechaLimite != null ? fechaLimite : "sin fecha",
                prioridadCalculada);

        if (prioridadManual != null && prioridadManual.ordinal() > prioridadCalculada.ordinal()) {
            base += " Se conserva la prioridad manual mas alta: " + prioridadManual + ".";
        }

        if (justificacionManual != null && !justificacionManual.isBlank()) {
            base = justificacionManual.trim() + " | " + base;
        }

        return base.length() <= 500 ? base : base.substring(0, 500);
    }
}