package co.edu.uniquindio.triage.dto.request;

import co.edu.uniquindio.triage.domain.enums.TipoPrioridad;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AsignarPrioridadRequest {

    @NotNull(message = "El tipo de prioridad es obligatorio")
    private TipoPrioridad tipoPrioridad;

    @NotBlank(message = "La justificación es obligatoria")
    private String justificacion;

    @NotNull(message = "El id del responsable es obligatorio")
    private Long idResponsable;

    private String observaciones;
}
