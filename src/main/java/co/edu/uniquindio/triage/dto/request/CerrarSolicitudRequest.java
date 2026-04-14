package co.edu.uniquindio.triage.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CerrarSolicitudRequest {

    @NotNull(message = "El id del responsable es obligatorio")
    private Long idResponsable;

    @NotBlank(message = "Las observaciones de cierre son obligatorias")
    private String observaciones;
}
