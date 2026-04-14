package co.edu.uniquindio.triage.dto.request;

import co.edu.uniquindio.triage.domain.enums.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

public class AuthRequests {

    @Getter @Setter
    public static class LoginRequest {
        @NotBlank(message = "La cédula es obligatoria")
        private String cedula;
        @NotBlank(message = "La contraseña es obligatoria")
        private String password;
    }

    @Getter @Setter
    public static class RegistroUsuarioRequest {
        @NotBlank(message = "El nombre es obligatorio")
        private String nombre;
        @NotBlank @Email(message = "Email inválido")
        private String email;
        @NotNull(message = "El rol es obligatorio")
        private Rol rol;
        @NotBlank(message = "La cédula es obligatoria")
        private String cedula;
        @NotBlank(message = "La contraseña es obligatoria")
        private String password;
    }

    @Getter @Setter
    public static class ActivacionCuentaRequest {
        @NotBlank
        private String cedula;
        @NotBlank
        private String codigo;
    }

    @Getter @Setter
    public static class RecuperarPasswordRequest {
        @NotBlank @Email
        private String correo;
    }

    @Getter @Setter
    public static class RestablecerPasswordRequest {
        @NotBlank @Email
        private String correo;
        @NotBlank
        private String codigo;
        @NotBlank
        private String newPassword;
    }
}
