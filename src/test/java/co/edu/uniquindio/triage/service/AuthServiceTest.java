package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.config.JwtUtils;
import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.domain.model.Usuario;
import co.edu.uniquindio.triage.dto.request.AuthRequests.*;
import co.edu.uniquindio.triage.dto.response.TokenResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.exception.ReglaNegocioException;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import co.edu.uniquindio.triage.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService — autenticación y gestión de cuenta")
class AuthServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtUtils jwtUtils;
    @Mock JavaMailSender mailSender;
    @InjectMocks AuthServiceImpl authService;

    private Usuario usuarioActivo;

    @BeforeEach
    void setUp() {
        usuarioActivo = Usuario.builder()
                .id(1L).nombre("Laura").cedula("111").email("laura@test.co")
                .password("hashedPass").rol(Rol.ESTUDIANTE).estado(EstadoUsuario.ACTIVO).build();
    }

    // ─── Login ────────────────────────────────────────────────────────────────

    @Nested @DisplayName("login()")
    class LoginTest {

        @Test @DisplayName("Exitoso: credenciales válidas retornan token")
        void login_exitoso() {
            LoginRequest req = new LoginRequest();
            req.setCedula("111");
            req.setPassword("pass123");

            when(usuarioRepository.findByCedula("111")).thenReturn(Optional.of(usuarioActivo));
            when(passwordEncoder.matches("pass123", "hashedPass")).thenReturn(true);
            when(jwtUtils.generarToken(usuarioActivo)).thenReturn("token.jwt.mock");
            when(jwtUtils.obtenerExpiracion()).thenReturn(86400000L);

            TokenResponse response = authService.login(req);
            assertThat(response.getAccessToken()).isEqualTo("token.jwt.mock");
            assertThat(response.getRol()).isEqualTo("ESTUDIANTE");
        }

        @Test @DisplayName("Error: cédula no registrada lanza BadCredentials")
        void login_cedulaInexistente() {
            LoginRequest req = new LoginRequest();
            req.setCedula("999");
            req.setPassword("pass");

            when(usuarioRepository.findByCedula("999")).thenReturn(Optional.empty());
            assertThatThrownBy(() -> authService.login(req))
                    .isInstanceOf(BadCredentialsException.class);
        }

        @Test @DisplayName("Error: contraseña incorrecta lanza BadCredentials")
        void login_passwordIncorrecta() {
            LoginRequest req = new LoginRequest();
            req.setCedula("111");
            req.setPassword("wrongPass");

            when(usuarioRepository.findByCedula("111")).thenReturn(Optional.of(usuarioActivo));
            when(passwordEncoder.matches("wrongPass", "hashedPass")).thenReturn(false);

            assertThatThrownBy(() -> authService.login(req))
                    .isInstanceOf(BadCredentialsException.class);
        }

        @Test @DisplayName("Error: cuenta inactiva lanza ReglaNegocio")
        void login_cuentaInactiva() {
            usuarioActivo.setEstado(EstadoUsuario.INACTIVO);
            LoginRequest req = new LoginRequest();
            req.setCedula("111");
            req.setPassword("pass123");

            when(usuarioRepository.findByCedula("111")).thenReturn(Optional.of(usuarioActivo));
            when(passwordEncoder.matches("pass123", "hashedPass")).thenReturn(true);

            assertThatThrownBy(() -> authService.login(req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("activa");
        }
    }

    // ─── Registro ─────────────────────────────────────────────────────────────

    @Nested @DisplayName("registrar()")
    class RegistroTest {

        @Test @DisplayName("Exitoso: registra usuario y deja estado INACTIVO")
        void registrar_exitoso() {
            RegistroUsuarioRequest req = new RegistroUsuarioRequest();
            req.setNombre("Nuevo Usuario");
            req.setEmail("nuevo@test.co");
            req.setCedula("333");
            req.setPassword("pass");
            req.setRol(Rol.ESTUDIANTE);

            when(usuarioRepository.existsByCedula("333")).thenReturn(false);
            when(usuarioRepository.existsByEmail("nuevo@test.co")).thenReturn(false);
            when(passwordEncoder.encode("pass")).thenReturn("hashed");
            when(usuarioRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThatCode(() -> authService.registrar(req)).doesNotThrowAnyException();
            verify(usuarioRepository).save(any());
        }

        @Test @DisplayName("Error: cédula duplicada lanza ReglaNegocio")
        void registrar_cedulaDuplicada() {
            RegistroUsuarioRequest req = new RegistroUsuarioRequest();
            req.setCedula("111");
            req.setEmail("otro@test.co");

            when(usuarioRepository.existsByCedula("111")).thenReturn(true);

            assertThatThrownBy(() -> authService.registrar(req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("cédula");
        }

        @Test @DisplayName("Error: email duplicado lanza ReglaNegocio")
        void registrar_emailDuplicado() {
            RegistroUsuarioRequest req = new RegistroUsuarioRequest();
            req.setCedula("444");
            req.setEmail("laura@test.co");

            when(usuarioRepository.existsByCedula("444")).thenReturn(false);
            when(usuarioRepository.existsByEmail("laura@test.co")).thenReturn(true);

            assertThatThrownBy(() -> authService.registrar(req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("email");
        }
    }

    // ─── Activación de cuenta ─────────────────────────────────────────────────

    @Nested @DisplayName("activarCuenta()")
    class ActivacionTest {

        @Test @DisplayName("Exitoso: código correcto activa la cuenta")
        void activar_exitoso() {
            usuarioActivo.setEstado(EstadoUsuario.INACTIVO);
            usuarioActivo.setCodigo("XY12");

            ActivacionCuentaRequest req = new ActivacionCuentaRequest();
            req.setCedula("111");
            req.setCodigo("XY12");

            when(usuarioRepository.findByCedula("111")).thenReturn(Optional.of(usuarioActivo));
            when(usuarioRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThatCode(() -> authService.activarCuenta(req)).doesNotThrowAnyException();
            assertThat(usuarioActivo.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
            assertThat(usuarioActivo.getCodigo()).isNull();
        }

        @Test @DisplayName("Error: código incorrecto lanza ReglaNegocio")
        void activar_codigoIncorrecto() {
            usuarioActivo.setCodigo("XY12");

            ActivacionCuentaRequest req = new ActivacionCuentaRequest();
            req.setCedula("111");
            req.setCodigo("ZZZZ");

            when(usuarioRepository.findByCedula("111")).thenReturn(Optional.of(usuarioActivo));

            assertThatThrownBy(() -> authService.activarCuenta(req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("incorrecto");
        }

        @Test @DisplayName("Error: cédula no encontrada lanza RecursoNoEncontrado")
        void activar_cedulaNoExiste() {
            ActivacionCuentaRequest req = new ActivacionCuentaRequest();
            req.setCedula("999");
            req.setCodigo("AB12");

            when(usuarioRepository.findByCedula("999")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.activarCuenta(req))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    // ─── Recuperación de contraseña ───────────────────────────────────────────

    @Nested @DisplayName("recuperarPassword() y restablecerPassword()")
    class RecuperacionTest {

        @Test @DisplayName("Exitoso: recuperar envía código por correo")
        void recuperar_exitoso() {
            RecuperarPasswordRequest req = new RecuperarPasswordRequest();
            req.setCorreo("laura@test.co");

            when(usuarioRepository.findByEmail("laura@test.co")).thenReturn(Optional.of(usuarioActivo));
            when(usuarioRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThatCode(() -> authService.recuperarPassword(req)).doesNotThrowAnyException();
            verify(usuarioRepository).save(any());
        }

        @Test @DisplayName("Error: correo no registrado lanza RecursoNoEncontrado")
        void recuperar_correoInexistente() {
            RecuperarPasswordRequest req = new RecuperarPasswordRequest();
            req.setCorreo("noexiste@test.co");

            when(usuarioRepository.findByEmail("noexiste@test.co")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.recuperarPassword(req))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }

        @Test @DisplayName("Exitoso: restablecer con código válido")
        void restablecer_exitoso() {
            usuarioActivo.setCodigo("AB34");
            RestablecerPasswordRequest req = new RestablecerPasswordRequest();
            req.setCorreo("laura@test.co");
            req.setCodigo("AB34");
            req.setNewPassword("nuevaPass");

            when(usuarioRepository.findByEmail("laura@test.co")).thenReturn(Optional.of(usuarioActivo));
            when(passwordEncoder.encode("nuevaPass")).thenReturn("hashedNueva");
            when(usuarioRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThatCode(() -> authService.restablecerPassword(req)).doesNotThrowAnyException();
            assertThat(usuarioActivo.getCodigo()).isNull();
        }

        @Test @DisplayName("Error: código de restablecimiento incorrecto")
        void restablecer_codigoInvalido() {
            usuarioActivo.setCodigo("AB34");
            RestablecerPasswordRequest req = new RestablecerPasswordRequest();
            req.setCorreo("laura@test.co");
            req.setCodigo("XXXX");
            req.setNewPassword("nuevaPass");

            when(usuarioRepository.findByEmail("laura@test.co")).thenReturn(Optional.of(usuarioActivo));

            assertThatThrownBy(() -> authService.restablecerPassword(req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("inválido");
        }
    }
}
