package co.edu.uniquindio.triage.repository;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@DisplayName("SolicitudRepository — pruebas de persistencia")
class SolicitudRepositoryTest {

    @Autowired SolicitudRepository solicitudRepository;
    @Autowired UsuarioRepository usuarioRepository;

    private Usuario estudiante;
    private Usuario gestor;

    @BeforeEach
    void setUp() {
        estudiante = usuarioRepository.save(Usuario.builder()
                .nombre("Estudiante Test")
                .email("est@test.co")
                .cedula("111")
                .password("pass")
                .rol(Rol.ESTUDIANTE)
                .estado(EstadoUsuario.ACTIVO)
                .build());

        gestor = usuarioRepository.save(Usuario.builder()
                .nombre("Gestor Test")
                .email("ges@test.co")
                .cedula("222")
                .password("pass")
                .rol(Rol.GESTOR_SOLICITUDES)
                .estado(EstadoUsuario.ACTIVO)
                .build());
    }

    @Test
    @DisplayName("Debe guardar y recuperar una solicitud por ID")
    void guardarYRecuperar() {
        SolicitudAcademica s = SolicitudAcademica.builder()
                .descripcion("Necesito homologar materias de otra universidad")
                .canalOrigen(CanalOrigen.CORREO)
                .tipoSolicitud(TipoSolicitud.HOMOLOGACION)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(estudiante)
                .build();

        SolicitudAcademica guardada = solicitudRepository.save(s);

        Optional<SolicitudAcademica> encontrada = solicitudRepository.findById(guardada.getId());
        assertThat(encontrada).isPresent();
        assertThat(encontrada.get().getDescripcion()).contains("homologar");
    }

    @Test
    @DisplayName("findByIdConHistorial debe cargar el historial correctamente")
    void findByIdConHistorial() {
        SolicitudAcademica s = SolicitudAcademica.builder()
                .descripcion("Consulta sobre cupos disponibles")
                .canalOrigen(CanalOrigen.CSU)
                .tipoSolicitud(TipoSolicitud.SOLICITUD_CUPO)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(estudiante)
                .build();

        HistorialSolicitud h = HistorialSolicitud.builder()
                .accion(AccionHistorial.CREACION)
                .responsable(estudiante)
                .observaciones("Creada")
                .build();
        s.agregarHistorial(h);

        SolicitudAcademica guardada = solicitudRepository.save(s);
        Optional<SolicitudAcademica> resultado = solicitudRepository.findByIdConHistorial(guardada.getId());

        assertThat(resultado).isPresent();
        assertThat(resultado.get().getHistoria()).hasSize(1);
        assertThat(resultado.get().getHistoria().get(0).getAccion()).isEqualTo(AccionHistorial.CREACION);
    }

    @Test
    @DisplayName("buscarConFiltros filtra correctamente por estado")
    void buscarConFiltrosPorEstado() {
        solicitudRepository.save(SolicitudAcademica.builder()
                .descripcion("Solicitud A")
                .canalOrigen(CanalOrigen.SAC)
                .tipoSolicitud(TipoSolicitud.CONSULTA_ACADEMICA)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(estudiante)
                .build());

        solicitudRepository.save(SolicitudAcademica.builder()
                .descripcion("Solicitud B")
                .canalOrigen(CanalOrigen.CORREO)
                .tipoSolicitud(TipoSolicitud.CANCELACION_ASIGNATURAS)
                .estadoSolicitud(EstadoSolicitud.CLASIFICADA)
                .solicitante(estudiante)
                .responsable(gestor)
                .build());

        List<SolicitudAcademica> registradas = solicitudRepository
                .buscarConFiltros(EstadoSolicitud.REGISTRADA, null, null, null, null);

        assertThat(registradas).hasSize(1);
        assertThat(registradas.get(0).getDescripcion()).isEqualTo("Solicitud A");
    }
}
