package co.edu.uniquindio.triage.dto.request;

import co.edu.uniquindio.triage.domain.enums.EstadoSolicitud;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CambiarEstadoRequest {

    @NotNull(message = "El estado es obligatorio")
    private EstadoSolicitud estadoSolicitud;

    @NotNull(message = "El id del responsable es obligatorio")
    private Long idResponsable;

    private String observaciones;
}
