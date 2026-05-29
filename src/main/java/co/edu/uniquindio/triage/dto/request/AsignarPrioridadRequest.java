package co.edu.uniquindio.triage.dto.request;

import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class AsignarPrioridadRequest {

    private TipoPrioridad tipoPrioridad;

    @Size(max = 300, message = "La justificacion no puede superar 300 caracteres")
    private String justificacion;

    @Min(value = 1, message = "El impacto debe estar entre 1 y 5")
    @Max(value = 5, message = "El impacto debe estar entre 1 y 5")
    private Integer impacto;

    private LocalDate fechaLimite;

    @NotNull(message = "El id del responsable es obligatorio")
    private Long idResponsable;

    private String observaciones;
}