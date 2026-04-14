package co.edu.uniquindio.triage.dto.request;

import co.edu.uniquindio.triage.domain.enums.TipoSolicitud;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClasificarSolicitudRequest {

    @NotNull(message = "El tipo de solicitud es obligatorio")
    private TipoSolicitud tipoSolicitud;

    @NotNull(message = "El id del responsable es obligatorio")
    private Long idResponsable;

    private String observaciones;
}
