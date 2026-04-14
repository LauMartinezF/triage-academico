package co.edu.uniquindio.triage.controller;

import co.edu.uniquindio.triage.dto.request.AuthRequests.*;
import co.edu.uniquindio.triage.dto.response.TokenResponse;
import co.edu.uniquindio.triage.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticacion", description = "Operaciones relacionadas con autorización y control de acceso por roles")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/activacion-cuenta")
    @Operation(summary = "Activar cuenta con código")
    public ResponseEntity<Void> activarCuenta(@Valid @RequestBody ActivacionCuentaRequest request) {
        authService.activarCuenta(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/recuperar-password")
    @Operation(summary = "Solicitar recuperación de contraseña")
    public ResponseEntity<Void> recuperarPassword(@Valid @RequestBody RecuperarPasswordRequest request) {
        authService.recuperarPassword(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/password")
    @Operation(summary = "Restablecer contraseña")
    public ResponseEntity<Void> restablecerPassword(@Valid @RequestBody RestablecerPasswordRequest request) {
        authService.restablecerPassword(request);
        return ResponseEntity.ok().build();
    }
}
