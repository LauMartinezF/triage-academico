package co.edu.uniquindio.triage.repository;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.domain.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCedula(String cedula);

    Optional<Usuario> findByEmail(String email);

    boolean existsByCedula(String cedula);

    boolean existsByEmail(String email);

    List<Usuario> findByEstadoAndRolAndCedula(EstadoUsuario estado, Rol rol, String cedula);

    List<Usuario> findByEstado(EstadoUsuario estado);

    List<Usuario> findByRol(Rol rol);

    List<Usuario> findByEstadoAndRol(EstadoUsuario estado, Rol rol);
}
