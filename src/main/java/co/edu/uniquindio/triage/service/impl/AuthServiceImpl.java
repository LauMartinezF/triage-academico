package co.edu.uniquindio.triage.service.impl;

import co.edu.uniquindio.triage.config.JwtUtils;
import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import co.edu.uniquindio.triage.domain.model.Usuario;
import co.edu.uniquindio.triage.dto.request.AuthRequests.*;
import co.edu.uniquindio.triage.dto.response.TokenResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.exception.ReglaNegocioException;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import co.edu.uniquindio.triage.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final JavaMailSender mailSender;

    @Override
    public TokenResponse login(LoginRequest request) {
        log.info("Intento de login: {}", request.getCedula());

        Usuario usuario = usuarioRepository.findByCedula(request.getCedula())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new BadCredentialsException("Credenciales inválidas");
        }

        if (usuario.getEstado() != EstadoUsuario.ACTIVO) {
            throw new ReglaNegocioException("Cuenta no activa. Verifique su código de activación.");
        }

        return buildTokenResponse(usuario);
    }

    @Override
    public void registrar(RegistroUsuarioRequest request) {
        log.info("Registrando usuario: {}", request.getCedula());

        if (usuarioRepository.existsByCedula(request.getCedula())) {
            throw new ReglaNegocioException("Ya existe un usuario con esa cédula.");
        }
        if (usuarioRepository.existsByEmail(request.getEmail())) {
            throw new ReglaNegocioException("Ya existe un usuario con ese email.");
        }

        String codigo = generarCodigo();

        Usuario usuario = Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
                .cedula(request.getCedula())
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(request.getRol() != null ? request.getRol() : Rol.ESTUDIANTE)
                .estado(EstadoUsuario.INACTIVO)
                .codigo(codigo)
                .build();

        usuarioRepository.save(usuario);
        enviarCorreoActivacion(usuario.getEmail(), usuario.getNombre(), codigo);
        log.info("Usuario registrado, código de activación enviado a: {}", usuario.getEmail());
    }

    @Override
    public void activarCuenta(ActivacionCuentaRequest request) {
        Usuario usuario = usuarioRepository.findByCedula(request.getCedula())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        if (!request.getCodigo().equals(usuario.getCodigo())) {
            throw new ReglaNegocioException("Código de activación incorrecto.");
        }

        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setCodigo(null);
        usuarioRepository.save(usuario);
        log.info("Cuenta activada para: {}", usuario.getCedula());
    }

    @Override
    public void recuperarPassword(RecuperarPasswordRequest request) {
        Usuario usuario = usuarioRepository.findByEmail(request.getCorreo())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un usuario con ese correo."));

        String codigo = generarCodigo();
        usuario.setCodigo(codigo);
        usuarioRepository.save(usuario);

        enviarCorreoRecuperacion(usuario.getEmail(), usuario.getNombre(), codigo);
        log.info("Correo de recuperación enviado a: {}", usuario.getEmail());
    }

    @Override
    public void restablecerPassword(RestablecerPasswordRequest request) {
        Usuario usuario = usuarioRepository.findByEmail(request.getCorreo())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        if (!request.getCodigo().equals(usuario.getCodigo())) {
            throw new ReglaNegocioException("Código inválido o expirado.");
        }

        usuario.setPassword(passwordEncoder.encode(request.getNewPassword()));
        usuario.setCodigo(null);
        usuarioRepository.save(usuario);
        log.info("Contraseña restablecida para: {}", usuario.getEmail());
    }

    // --- Métodos auxiliares ---

    private TokenResponse buildTokenResponse(Usuario usuario) {
        return TokenResponse.builder()
                .accessToken(jwtUtils.generarToken(usuario))
                .tokenType("Bearer")
                .expiresIn(jwtUtils.obtenerExpiracion())
                .rol(usuario.getRol().name())
                .build();
    }

    private String generarCodigo() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private void enviarCorreoActivacion(String email, String nombre, String codigo) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(email);
            msg.setSubject("Activación de cuenta — Sistema de Solicitudes Académicas");
            msg.setText("Hola " + nombre + ",\n\n"
                    + "Tu código de activación es: " + codigo + "\n\n"
                    + "Ingresa este código en el sistema para activar tu cuenta.\n\n"
                    + "Universidad del Quindío");
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de activación a {}: {}", email, e.getMessage());
        }
    }

    private void enviarCorreoRecuperacion(String email, String nombre, String codigo) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(email);
            msg.setSubject("Recuperación de contraseña — Sistema de Solicitudes Académicas");
            msg.setText("Hola " + nombre + ",\n\n"
                    + "Tu código de recuperación es: " + codigo + "\n\n"
                    + "Usa este código para restablecer tu contraseña.\n\n"
                    + "Universidad del Quindío");
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de recuperación a {}: {}", email, e.getMessage());
        }
    }
}
