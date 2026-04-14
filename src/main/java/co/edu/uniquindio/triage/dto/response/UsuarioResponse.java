package co.edu.uniquindio.triage.dto.response;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UsuarioResponse {
    private Long id;
    private String nombre;
    private String email;
    private String cedula;
    private Rol rol;
    private EstadoUsuario estado;
}
