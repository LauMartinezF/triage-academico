package co.edu.uniquindio.triage.config;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.domain.model.Usuario;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Carga datos iniciales en perfil DEV para facilitar pruebas.
 * No se ejecuta en producción (@Profile("dev")).
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (usuarioRepository.count() > 0) return;

        Usuario admin = Usuario.builder()
                .nombre("Administrador Sistema")
                .email("admin@uniquindio.edu.co")
                .cedula("1000000001")
                .password(passwordEncoder.encode("admin123"))
                .rol(Rol.ADMINISTRADOR)
                .estado(EstadoUsuario.ACTIVO)
                .build();

        Usuario gestor = Usuario.builder()
                .nombre("Gestor Académico")
                .email("gestor@uniquindio.edu.co")
                .cedula("1000000002")
                .password(passwordEncoder.encode("gestor123"))
                .rol(Rol.GESTOR_SOLICITUDES)
                .estado(EstadoUsuario.ACTIVO)
                .build();

        Usuario estudiante = Usuario.builder()
                .nombre("Estudiante Demo")
                .email("estudiante@uniquindio.edu.co")
                .cedula("1000000003")
                .password(passwordEncoder.encode("estudiante123"))
                .rol(Rol.ESTUDIANTE)
                .estado(EstadoUsuario.ACTIVO)
                .build();

        usuarioRepository.save(admin);
        usuarioRepository.save(gestor);
        usuarioRepository.save(estudiante);

        log.info("=== Datos iniciales cargados ===");
        log.info("Admin:      cédula=1000000001  password=admin123");
        log.info("Gestor:     cédula=1000000002  password=gestor123");
        log.info("Estudiante: cédula=1000000003  password=estudiante123");
    }
}
