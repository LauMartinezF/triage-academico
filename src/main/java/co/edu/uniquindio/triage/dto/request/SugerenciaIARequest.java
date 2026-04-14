package co.edu.uniquindio.triage.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SugerenciaIARequest {

    @NotBlank(message = "La descripción es obligatoria para generar la sugerencia")
    private String descripcion;
}
