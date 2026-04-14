package co.edu.uniquindio.triage.domain.model;

import co.edu.uniquindio.triage.domain.enums.EstadoUsuario;
import co.edu.uniquindio.triage.domain.enums.Rol;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Entidad que representa un usuario del sistema de triage académico.
 * El usuario puede ser ESTUDIANTE, GESTOR_SOLICITUDES o ADMINISTRADOR.
 * Incluye manejo de activación de cuenta por código y recuperación de contraseña.
 */
@Entity
@Table(name = "usuarios", indexes = {
        @Index(name = "idx_usuario_cedula", columnList = "cedula"),
        @Index(name = "idx_usuario_email", columnList = "email"),
        @Index(name = "idx_usuario_estado", columnList = "estado")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Column(name = "email", unique = true, nullable = false, length = 150)
    private String email;

    @Column(name = "cedula", unique = true, nullable = false, length = 20)
    private String cedula;

    @Column(name = "password", nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 30)
    private Rol rol;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoUsuario estado;

    /**
     * Código de activación (4 caracteres alfanuméricos).
     * También se reutiliza para recuperación de contraseña.
     */
    @Column(name = "codigo", length = 10)
    private String codigo;

    @OneToMany(mappedBy = "solicitante", fetch = FetchType.LAZY)
    @Builder.Default
    private List<SolicitudAcademica> solicitudes = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (estado == null) {
            estado = EstadoUsuario.INACTIVO;
        }
    }
}
