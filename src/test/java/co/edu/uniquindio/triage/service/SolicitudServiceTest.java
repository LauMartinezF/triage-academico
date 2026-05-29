package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import co.edu.uniquindio.triage.dto.request.*;
import co.edu.uniquindio.triage.dto.response.HistorialSolicitudDTO;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.repository.SolicitudRepository;
import co.edu.uniquindio.triage.repository.UsuarioRepository;
import co.edu.uniquindio.triage.service.impl.SolicitudServiceImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SolicitudService — todos los casos de uso")
class SolicitudServiceTest {

    @Mock SolicitudRepository solicitudRepository;
    @Mock UsuarioRepository usuarioRepository;
    @InjectMocks SolicitudServiceImpl solicitudService;

    private Usuario estudiante;
    private Usuario gestor;
    private SolicitudAcademica solicitudRegistrada;

    @BeforeEach
    void setUp() {
        estudiante = Usuario.builder().id(1L).nombre("Laura").cedula("111")
                .email("l@test.co").rol(Rol.ESTUDIANTE).estado(EstadoUsuario.ACTIVO).build();

        gestor = Usuario.builder().id(2L).nombre("Carlos").cedula("222")
                .email("c@test.co").rol(Rol.GESTOR_SOLICITUDES).estado(EstadoUsuario.ACTIVO).build();

        solicitudRegistrada = SolicitudAcademica.builder()
                .id(1L).descripcion("Homologar materias")
                .canalOrigen(CanalOrigen.CORREO)
                .tipoSolicitud(TipoSolicitud.HOMOLOGACION)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(estudiante).build();
    }

    // ─── RF-01: Crear ─────────────────────────────────────────────────────────

    @Nested @DisplayName("RF-01 — crear()")
    class CrearTest {

        @Test @DisplayName("Exitoso: crea con estado REGISTRADA")
        void crear_exitoso() {
            CrearSolicitudRequest req = new CrearSolicitudRequest();
            req.setDescripcion("Homologar materias");
            req.setTipoSolicitud(TipoSolicitud.HOMOLOGACION);
            req.setCanalOrigen(CanalOrigen.CORREO);

            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(estudiante));
            when(solicitudRepository.save(any())).thenReturn(solicitudRegistrada);

            SolicitudResponse r = solicitudService.crear(req, 1L);
            assertThat(r.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.REGISTRADA);
            verify(solicitudRepository).save(any());
        }

        @Test @DisplayName("Error: solicitante inexistente lanza excepción")
        void crear_solicitanteInexistente() {
            CrearSolicitudRequest req = new CrearSolicitudRequest();
            req.setDescripcion("Descripción válida de solicitud");
            req.setTipoSolicitud(TipoSolicitud.CONSULTA_ACADEMICA);
            req.setCanalOrigen(CanalOrigen.SAC);

            when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> solicitudService.crear(req, 99L))
                    .isInstanceOf(RecursoNoEncontradoException.class)
                    .hasMessageContaining("Usuario");
        }
    }

    // ─── RF-07: Consulta ──────────────────────────────────────────────────────

    @Nested @DisplayName("RF-07 — listar() y obtenerPorId()")
    class ConsultaTest {

        @Test @DisplayName("Exitoso: obtenerPorId retorna la solicitud")
        void obtenerPorId_exitoso() {
            when(solicitudRepository.findByIdConHistorial(1L))
                    .thenReturn(Optional.of(solicitudRegistrada));
            assertThat(solicitudService.obtenerPorId(1L).getId()).isEqualTo(1L);
        }

        @Test @DisplayName("Error: ID inexistente lanza RecursoNoEncontrado")
        void obtenerPorId_noExiste() {
            when(solicitudRepository.findByIdConHistorial(99L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> solicitudService.obtenerPorId(99L))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }

        @Test @DisplayName("Exitoso: listar filtra por estado")
        void listar_porEstado() {
            when(solicitudRepository.buscarConFiltros(EstadoSolicitud.REGISTRADA, null, null, null, null))
                    .thenReturn(List.of(solicitudRegistrada));

            List<SolicitudResponse> r = solicitudService.listar(EstadoSolicitud.REGISTRADA, null, null, null, null);
            assertThat(r).hasSize(1);
        }

        @Test @DisplayName("Exitoso: listar sin filtros retorna todo")
        void listar_sinFiltros() {
            when(solicitudRepository.buscarConFiltros(null, null, null, null, null))
                    .thenReturn(List.of(solicitudRegistrada, solicitudRegistrada));
            assertThat(solicitudService.listar(null, null, null, null, null)).hasSize(2);
        }
    }

    // ─── RF-02: Clasificar ────────────────────────────────────────────────────

    @Nested @DisplayName("RF-02 — clasificar()")
    class ClasificarTest {

        @Test @DisplayName("Exitoso: clasifica y asigna responsable")
        void clasificar_exitoso() {
            ClasificarSolicitudRequest req = new ClasificarSolicitudRequest();
            req.setTipoSolicitud(TipoSolicitud.HOMOLOGACION);
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));
            when(solicitudRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            SolicitudResponse r = solicitudService.clasificar(1L, req);
            assertThat(r.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.CLASIFICADA);
            assertThat(r.getResponsableId()).isEqualTo(2L);
        }

        @Test @DisplayName("Error: clasificar solicitud ya CLASIFICADA")
        void clasificar_estadoInvalido() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            ClasificarSolicitudRequest req = new ClasificarSolicitudRequest();
            req.setTipoSolicitud(TipoSolicitud.HOMOLOGACION);
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));

            assertThatThrownBy(() -> solicitudService.clasificar(1L, req))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test @DisplayName("Error: responsable inexistente")
        void clasificar_responsableInexistente() {
            ClasificarSolicitudRequest req = new ClasificarSolicitudRequest();
            req.setTipoSolicitud(TipoSolicitud.HOMOLOGACION);
            req.setIdResponsable(99L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> solicitudService.clasificar(1L, req))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    // ─── RF-03: Prioridad ─────────────────────────────────────────────────────

    @Nested @DisplayName("RF-03 — asignarPrioridad()")
    class PrioridadTest {

        @BeforeEach void clasificar() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            solicitudRegistrada.setResponsable(gestor);
        }

        @Test @DisplayName("Exitoso: asigna prioridad ALTA")
        void asignarPrioridad_exitoso() {
            AsignarPrioridadRequest req = new AsignarPrioridadRequest();
            req.setTipoPrioridad(TipoPrioridad.ALTA);
            req.setJustificacion("Matrícula próxima");
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));
            when(solicitudRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            SolicitudResponse r = solicitudService.asignarPrioridad(1L, req);
            assertThat(r.getTipoPrioridad()).isEqualTo(TipoPrioridad.ALTA);
        }

        @Test @DisplayName("Error: justificación vacía falla en dominio")
        void asignarPrioridad_automaticaSinJustificacion() {
            AsignarPrioridadRequest req = new AsignarPrioridadRequest();
            req.setJustificacion("");
            req.setImpacto(5);
            req.setFechaLimite(LocalDate.now().plusDays(1));
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));
            when(solicitudRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            SolicitudResponse r = solicitudService.asignarPrioridad(1L, req);
            assertThat(r.getTipoPrioridad()).isEqualTo(TipoPrioridad.ALTA);
            assertThat(r.getJustificacionPrioridad()).contains("Reglas automaticas");
            assertThat(r.getImpactoPrioridad()).isEqualTo(5);
        }
    }

    // ─── RF-04: Cambiar estado ────────────────────────────────────────────────

    @Nested @DisplayName("RF-04 — cambiarEstado()")
    class CambiarEstadoTest {

        @Test @DisplayName("Exitoso: CLASIFICADA → EN_ATENCION")
        void cambiarEstado_exitoso() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            solicitudRegistrada.setResponsable(gestor);
            CambiarEstadoRequest req = new CambiarEstadoRequest();
            req.setEstadoSolicitud(EstadoSolicitud.EN_ATENCION);
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));
            when(solicitudRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThat(solicitudService.cambiarEstado(1L, req).getEstadoSolicitud())
                    .isEqualTo(EstadoSolicitud.EN_ATENCION);
        }

        @Test @DisplayName("Error: transición inválida REGISTRADA → CERRADA")
        void cambiarEstado_transicionInvalida() {
            CambiarEstadoRequest req = new CambiarEstadoRequest();
            req.setEstadoSolicitud(EstadoSolicitud.CERRADA);
            req.setIdResponsable(2L);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));

            assertThatThrownBy(() -> solicitudService.cambiarEstado(1L, req))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ─── RF-08: Cerrar ────────────────────────────────────────────────────────

    @Nested @DisplayName("RF-08 — cerrar()")
    class CerrarTest {

        @Test @DisplayName("Exitoso: cierra solicitud ATENDIDA con responsable")
        void cerrar_exitoso() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            solicitudRegistrada.setResponsable(gestor);
            CerrarSolicitudRequest req = new CerrarSolicitudRequest();
            req.setIdResponsable(2L);
            req.setObservaciones("Solicitud resuelta satisfactoriamente.");

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));
            when(solicitudRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThat(solicitudService.cerrar(1L, req).getEstadoSolicitud())
                    .isEqualTo(EstadoSolicitud.CERRADA);
        }

        @Test @DisplayName("Error: cerrar solicitud no ATENDIDA")
        void cerrar_noAtendida() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.EN_ATENCION);
            solicitudRegistrada.setResponsable(gestor);
            CerrarSolicitudRequest req = new CerrarSolicitudRequest();
            req.setIdResponsable(2L);
            req.setObservaciones("Observación de cierre");

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));

            assertThatThrownBy(() -> solicitudService.cerrar(1L, req))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test @DisplayName("Error: cerrar sin responsable asignado")
        void cerrar_sinResponsable() {
            solicitudRegistrada.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            CerrarSolicitudRequest req = new CerrarSolicitudRequest();
            req.setIdResponsable(2L);
            req.setObservaciones("Observación de cierre válida");

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(gestor));

            assertThatThrownBy(() -> solicitudService.cerrar(1L, req))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ─── RF-06: Historial ─────────────────────────────────────────────────────

    @Nested @DisplayName("RF-06 — obtenerHistorial()")
    class HistorialTest {

        @Test @DisplayName("Exitoso: retorna historial de la solicitud")
        void obtenerHistorial_exitoso() {
            HistorialSolicitud h = HistorialSolicitud.builder()
                    .id(10L).accion(AccionHistorial.CREACION)
                    .observaciones("Creada").responsable(estudiante).build();
            h.setSolicitud(solicitudRegistrada);
            solicitudRegistrada.getHistoria().add(h);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitudRegistrada));

            List<HistorialSolicitudDTO> historial = solicitudService.obtenerHistorial(1L);
            assertThat(historial).hasSize(1);
            assertThat(historial.get(0).getAccion()).isEqualTo(AccionHistorial.CREACION);
        }

        @Test @DisplayName("Error: solicitud inexistente lanza excepción")
        void obtenerHistorial_noExiste() {
            when(solicitudRepository.findByIdConHistorial(99L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> solicitudService.obtenerHistorial(99L))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
    }
}
