package co.edu.uniquindio.triage.service.impl;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.domain.model.Usuario;
import co.edu.uniquindio.triage.dto.request.AuthRequests.RegistroUsuarioRequest;
import co.edu.uniquindio.triage.dto.response.UsuarioResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.exception.ReglaNegocioException;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import co.edu.uniquindio.triage.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UsuarioResponse crearUsuario(RegistroUsuarioRequest request) {
        if (usuarioRepository.existsByCedula(request.getCedula())) {
            throw new ReglaNegocioException("Ya existe un usuario con esa cédula.");
        }
        if (usuarioRepository.existsByEmail(request.getEmail())) {
            throw new ReglaNegocioException("Ya existe un usuario con ese email.");
        }

        Usuario usuario = Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
                .cedula(request.getCedula())
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(request.getRol())
                .estado(EstadoUsuario.ACTIVO)
                .build();

        usuario = usuarioRepository.save(usuario);
        log.info("Usuario creado por admin: {}", usuario.getId());
        return toResponse(usuario);
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(Long id) {
        return usuarioRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar(EstadoUsuario estado, Rol rol, String cedula) {
        List<Usuario> usuarios;

        if (estado != null && rol != null) {
            usuarios = usuarioRepository.findByEstadoAndRol(estado, rol);
        } else if (estado != null) {
            usuarios = usuarioRepository.findByEstado(estado);
        } else if (rol != null) {
            usuarios = usuarioRepository.findByRol(rol);
        } else {
            usuarios = usuarioRepository.findAll();
        }

        // Filtro adicional por cédula si se indicó
        if (cedula != null && !cedula.isBlank()) {
            usuarios = usuarios.stream()
                    .filter(u -> u.getCedula().contains(cedula))
                    .toList();
        }

        return usuarios.stream().map(this::toResponse).toList();
    }

    // --- Mapeo ---

    private UsuarioResponse toResponse(Usuario u) {
        return UsuarioResponse.builder()
                .id(u.getId())
                .nombre(u.getNombre())
                .email(u.getEmail())
                .cedula(u.getCedula())
                .rol(u.getRol())
                .estado(u.getEstado())
                .build();
    }
}
