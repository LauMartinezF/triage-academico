package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.dto.request.AuthRequests.RegistroUsuarioRequest;
import co.edu.uniquindio.triage.dto.response.UsuarioResponse;

import java.util.List;

public interface UsuarioService {
    UsuarioResponse crearUsuario(RegistroUsuarioRequest request);
    UsuarioResponse obtenerPorId(Long id);
    List<UsuarioResponse> listar(EstadoUsuario estado, Rol rol, String cedula);
}
