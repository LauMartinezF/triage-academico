package co.edu.uniquindio.triage.repository;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@DisplayName("Repositorios — persistencia con H2")
class RepositorioTest {

    @Autowired SolicitudRepository solicitudRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired HistorialRepository historialRepository;

    private Usuario estudiante;
    private Usuario gestor;

    @BeforeEach
    void setUp() {
        estudiante = usuarioRepository.save(Usuario.builder()
                .nombre("Laura").email("laura@test.co").cedula("111")
                .password("pass").rol(Rol.ESTUDIANTE).estado(EstadoUsuario.ACTIVO).build());

        gestor = usuarioRepository.save(Usuario.builder()
                .nombre("Carlos").email("carlos@test.co").cedula("222")
                .password("pass").rol(Rol.GESTOR_SOLICITUDES).estado(EstadoUsuario.ACTIVO).build());
    }

    // ─── UsuarioRepository ────────────────────────────────────────────────────

    @Nested
    @DisplayName("UsuarioRepository")
    class UsuarioRepositoryTest {

        @Test
        @DisplayName("findByCedula encuentra usuario existente")
        void findByCedula_encontrado() {
            Optional<Usuario> resultado = usuarioRepository.findByCedula("111");
            assertThat(resultado).isPresent();
            assertThat(resultado.get().getNombre()).isEqualTo("Laura");
        }

        @Test
        @DisplayName("findByCedula retorna vacío para cédula inexistente")
        void findByCedula_noEncontrado() {
            assertThat(usuarioRepository.findByCedula("999")).isEmpty();
        }

        @Test
        @DisplayName("existsByCedula retorna true para cédula existente")
        void existsByCedula_true() {
            assertThat(usuarioRepository.existsByCedula("111")).isTrue();
        }

        @Test
        @DisplayName("existsByEmail retorna false para email inexistente")
        void existsByEmail_false() {
            assertThat(usuarioRepository.existsByEmail("noexiste@test.co")).isFalse();
        }

        @Test
        @DisplayName("findByRol filtra correctamente")
        void findByRol_filtraCorrectamente() {
            List<Usuario> gestores = usuarioRepository.findByRol(Rol.GESTOR_SOLICITUDES);
            assertThat(gestores).hasSize(1);
            assertThat(gestores.get(0).getNombre()).isEqualTo("Carlos");
        }

        @Test
        @DisplayName("findByEstado filtra por estado ACTIVO")
        void findByEstado_activos() {
            List<Usuario> activos = usuarioRepository.findByEstado(EstadoUsuario.ACTIVO);
            assertThat(activos).hasSize(2);
        }
    }

    // ─── SolicitudRepository ──────────────────────────────────────────────────

    @Nested
    @DisplayName("SolicitudRepository")
    class SolicitudRepositoryTests {

        private SolicitudAcademica crearSolicitud(EstadoSolicitud estado, TipoSolicitud tipo) {
            SolicitudAcademica s = SolicitudAcademica.builder()
                    .descripcion("Descripción de prueba para " + tipo)
                    .canalOrigen(CanalOrigen.CORREO)
                    .tipoSolicitud(tipo)
                    .estadoSolicitud(estado)
                    .solicitante(estudiante)
                    .build();
            return solicitudRepository.save(s);
        }

        @Test
        @DisplayName("Guardar y recuperar solicitud por ID")
        void guardarYRecuperar() {
            SolicitudAcademica guardada = crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.HOMOLOGACION);
            Optional<SolicitudAcademica> encontrada = solicitudRepository.findById(guardada.getId());
            assertThat(encontrada).isPresent();
            assertThat(encontrada.get().getDescripcion()).contains("HOMOLOGACION");
        }

        @Test
        @DisplayName("findByIdConHistorial carga historial correctamente")
        void findByIdConHistorial_cargaHistorial() {
            SolicitudAcademica s = crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.SOLICITUD_CUPO);
            HistorialSolicitud h = HistorialSolicitud.builder()
                    .accion(AccionHistorial.CREACION).observaciones("Creada").responsable(estudiante).build();
            s.agregarHistorial(h);
            solicitudRepository.save(s);

            Optional<SolicitudAcademica> resultado = solicitudRepository.findByIdConHistorial(s.getId());
            assertThat(resultado).isPresent();
            assertThat(resultado.get().getHistoria()).hasSize(1);
        }

        @Test
        @DisplayName("buscarConFiltros — filtra por estado REGISTRADA")
        void filtrarPorEstado() {
            crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.CONSULTA_ACADEMICA);
            crearSolicitud(EstadoSolicitud.CLASIFICADA, TipoSolicitud.HOMOLOGACION);

            List<SolicitudAcademica> resultado = solicitudRepository
                    .buscarConFiltros(EstadoSolicitud.REGISTRADA, null, null, null, null);
            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getEstadoSolicitud()).isEqualTo(EstadoSolicitud.REGISTRADA);
        }

        @Test
        @DisplayName("buscarConFiltros — filtra por tipo de solicitud")
        void filtrarPorTipo() {
            crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.HOMOLOGACION);
            crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.CANCELACION_ASIGNATURAS);

            List<SolicitudAcademica> resultado = solicitudRepository
                    .buscarConFiltros(null, TipoSolicitud.HOMOLOGACION, null, null, null);
            assertThat(resultado).hasSize(1);
        }

        @Test
        @DisplayName("buscarConFiltros — sin filtros retorna todas")
        void sinFiltrosRetornaTodas() {
            crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.CONSULTA_ACADEMICA);
            crearSolicitud(EstadoSolicitud.CLASIFICADA, TipoSolicitud.SOLICITUD_CUPO);
            crearSolicitud(EstadoSolicitud.ATENDIDA, TipoSolicitud.REGISTRO_ASIGNATURAS);

            List<SolicitudAcademica> resultado = solicitudRepository
                    .buscarConFiltros(null, null, null, null, null);
            assertThat(resultado).hasSize(3);
        }

        @Test
        @DisplayName("buscarConFiltros — filtra por solicitante")
        void filtrarPorSolicitante() {
            crearSolicitud(EstadoSolicitud.REGISTRADA, TipoSolicitud.HOMOLOGACION);

            List<SolicitudAcademica> resultado = solicitudRepository
                    .buscarConFiltros(null, null, null, null, estudiante.getId());
            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getSolicitante().getId()).isEqualTo(estudiante.getId());
        }
    }

    // ─── HistorialRepository ──────────────────────────────────────────────────

    @Nested
    @DisplayName("HistorialRepository")
    class HistorialRepositoryTests {

        @Test
        @DisplayName("findByIdConResponsable carga el responsable correctamente")
        void findByIdConResponsable() {
            SolicitudAcademica s = solicitudRepository.save(
                    SolicitudAcademica.builder()
                            .descripcion("Solicitud test historial")
                            .canalOrigen(CanalOrigen.SAC)
                            .tipoSolicitud(TipoSolicitud.CONSULTA_ACADEMICA)
                            .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                            .solicitante(estudiante).build());

            HistorialSolicitud h = HistorialSolicitud.builder()
                    .accion(AccionHistorial.CREACION)
                    .observaciones("Creada en test")
                    .responsable(gestor)
                    .build();
            s.agregarHistorial(h);
            solicitudRepository.save(s);

            Long historialId = s.getHistoria().get(0).getId();
            Optional<HistorialSolicitud> resultado = historialRepository.findByIdConResponsable(historialId);

            assertThat(resultado).isPresent();
            assertThat(resultado.get().getResponsable().getNombre()).isEqualTo("Carlos");
        }

        @Test
        @DisplayName("findByIdConResponsable retorna vacío para ID inexistente")
        void findByIdConResponsable_noEncontrado() {
            assertThat(historialRepository.findByIdConResponsable(999L)).isEmpty();
        }
    }
}
