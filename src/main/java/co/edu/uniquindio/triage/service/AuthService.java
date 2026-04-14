package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.dto.request.AuthRequests.*;
import co.edu.uniquindio.triage.dto.response.TokenResponse;

public interface AuthService {
    TokenResponse login(LoginRequest request);
    void registrar(RegistroUsuarioRequest request);
    void activarCuenta(ActivacionCuentaRequest request);
    void recuperarPassword(RecuperarPasswordRequest request);
    void restablecerPassword(RestablecerPasswordRequest request);
}
