package co.edu.uniquindio.triage.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConfirmacionIARequest {

    @NotNull(message = "El campo confirmar es obligatorio")
    private Boolean confirmar;

    @NotNull(message = "El tipo de sugerencia es obligatorio")
    private TipoSugerencia tipoSugerencia;

    public enum TipoSugerencia {
        RESUMEN,
        SUGERENCIA
    }
}
