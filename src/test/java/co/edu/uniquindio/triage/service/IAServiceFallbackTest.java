package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import co.edu.uniquindio.triage.dto.request.ConfirmacionIARequest;
import co.edu.uniquindio.triage.dto.request.SugerenciaIARequest;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.exception.RecursoNoEncontradoException;
import co.edu.uniquindio.triage.exception.ReglaNegocioException;
import co.edu.uniquindio.triage.repository.SolicitudRepository;
import co.edu.uniquindio.triage.service.impl.IAServiceFallbackImpl;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("IAService Fallback — RF-09, RF-10, RF-11")
class IAServiceFallbackTest {

    @Mock SolicitudRepository solicitudRepository;
    @Mock SolicitudService solicitudService;
    @InjectMocks IAServiceFallbackImpl iaService;

    private Usuario estudiante;
    private SolicitudAcademica solicitud;

    @BeforeEach
    void setUp() {
        estudiante = Usuario.builder().id(1L).nombre("Laura").cedula("111")
                .email("l@test.co").rol(Rol.ESTUDIANTE).estado(EstadoUsuario.ACTIVO).build();

        solicitud = SolicitudAcademica.builder()
                .id(1L).descripcion("Quiero cancelar una asignatura")
                .canalOrigen(CanalOrigen.CORREO)
                .tipoSolicitud(TipoSolicitud.CANCELACION_ASIGNATURAS)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .fechaRegistro(java.time.LocalDateTime.now())
                .solicitante(estudiante).build();
    }

    // ─── RF-09: Resumen ───────────────────────────────────────────────────────

    @Nested @DisplayName("RF-09 — generarResumen()")
    class ResumenTest {

        @Test @DisplayName("Exitoso: genera resumen y lo persiste como sugerencia IA pendiente")
        void generarResumen_exitoso() {
            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));
            when(solicitudRepository.save(any())).thenReturn(solicitud);

            Map<String, String> resultado = iaService.generarResumen(1L);

            assertThat(resultado).containsKey("resumenGeneral");
            assertThat(resultado.get("resumenGeneral")).isNotBlank();
            assertThat(solicitud.getSugerenciaIa()).isNotNull();
            assertThat(solicitud.getSugerenciaIa().getPendiente()).isTrue();
        }

        @Test @DisplayName("El resumen incluye datos clave de la solicitud")
        void generarResumen_contieneDatos() {
            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));
            when(solicitudRepository.save(any())).thenReturn(solicitud);

            Map<String, String> resultado = iaService.generarResumen(1L);
            String resumen = resultado.get("resumenGeneral");

            assertThat(resumen).contains("REGISTRADA");
            assertThat(resumen).contains("Laura");
        }

        @Test @DisplayName("Error: solicitud inexistente lanza RecursoNoEncontrado")
        void generarResumen_solicitudInexistente() {
            when(solicitudRepository.findByIdConHistorial(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> iaService.generarResumen(99L))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    // ─── RF-10: Sugerencia ────────────────────────────────────────────────────

    @Nested @DisplayName("RF-10 — generarSugerencia()")
    class SugerenciaTest {

        @Test @DisplayName("Infiere HOMOLOGACION por palabra clave 'homolog'")
        void sugerencia_homologacion() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Necesito homologar materias de otra universidad");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r.get("tipoSugerido")).isEqualTo("HOMOLOGACION");
        }

        @Test @DisplayName("Infiere CANCELACION_ASIGNATURAS por 'cancelar'")
        void sugerencia_cancelacion() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Quiero cancelar una asignatura urgente");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r.get("tipoSugerido")).isEqualTo("CANCELACION_ASIGNATURAS");
        }

        @Test @DisplayName("Infiere SOLICITUD_CUPO por 'cupo'")
        void sugerencia_cupo() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Solicito cupo en la asignatura de cálculo");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r.get("tipoSugerido")).isEqualTo("SOLICITUD_CUPO");
        }

        @Test @DisplayName("Infiere prioridad CRITICA por 'urgente'")
        void sugerencia_prioridadCritica() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Necesito solución urgente e inmediata");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r.get("prioridadSugerida")).isEqualTo("CRITICA");
        }

        @Test @DisplayName("Infiere prioridad BAJA para texto sin indicadores de urgencia")
        void sugerencia_prioridadBaja() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Tengo una consulta general sobre el programa");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r.get("prioridadSugerida")).isEqualTo("BAJA");
        }

        @Test @DisplayName("La respuesta siempre incluye justificación")
        void sugerencia_incluyeJustificacion() {
            SugerenciaIARequest req = new SugerenciaIARequest();
            req.setDescripcion("Necesito registrar asignaturas para este semestre");

            Map<String, String> r = iaService.generarSugerencia(req);
            assertThat(r).containsKeys("tipoSugerido", "prioridadSugerida", "justificacionPrioridad");
            assertThat(r.get("justificacionPrioridad")).isNotBlank();
        }
    }

    // ─── Confirmación de sugerencia ───────────────────────────────────────────

    @Nested @DisplayName("confirmarSugerencia()")
    class ConfirmacionTest {

        @BeforeEach void setSugerencia() {
            solicitud.setSugerenciaIa(SugerenciaIA.builder()
                    .tipoSugerido(TipoSolicitud.CANCELACION_ASIGNATURAS)
                    .prioridadSugerida(TipoPrioridad.MEDIA)
                    .pendiente(true).build());
        }

        @Test @DisplayName("Exitoso: confirmar marca sugerencia como no pendiente")
        void confirmar_exitoso() {
            ConfirmacionIARequest req = new ConfirmacionIARequest();
            req.setConfirmar(true);
            req.setTipoSugerencia(ConfirmacionIARequest.TipoSugerencia.SUGERENCIA);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));
            when(solicitudRepository.save(any())).thenReturn(solicitud);
            when(solicitudService.obtenerPorId(1L)).thenReturn(SolicitudResponse.builder()
                    .id(1L).estadoSolicitud(EstadoSolicitud.REGISTRADA)
                    .solicitanteId(1L).solicitanteNombre("Laura")
                    .canalOrigen(CanalOrigen.CORREO).build());

            SolicitudResponse r = iaService.confirmarSugerencia(1L, req);
            assertThat(solicitud.getSugerenciaIa().getPendiente()).isFalse();
            assertThat(r).isNotNull();
        }

        @Test @DisplayName("Exitoso: rechazar también marca como no pendiente")
        void rechazar_exitoso() {
            ConfirmacionIARequest req = new ConfirmacionIARequest();
            req.setConfirmar(false);
            req.setTipoSugerencia(ConfirmacionIARequest.TipoSugerencia.RESUMEN);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));
            when(solicitudRepository.save(any())).thenReturn(solicitud);
            when(solicitudService.obtenerPorId(1L)).thenReturn(SolicitudResponse.builder()
                    .id(1L).estadoSolicitud(EstadoSolicitud.REGISTRADA)
                    .solicitanteId(1L).solicitanteNombre("Laura")
                    .canalOrigen(CanalOrigen.CORREO).build());

            iaService.confirmarSugerencia(1L, req);
            assertThat(solicitud.getSugerenciaIa().getPendiente()).isFalse();
        }

        @Test @DisplayName("Error: no hay sugerencia pendiente lanza ReglaNegocio")
        void confirmar_sinSugerenciaPendiente() {
            solicitud.getSugerenciaIa().setPendiente(false);
            ConfirmacionIARequest req = new ConfirmacionIARequest();
            req.setConfirmar(true);
            req.setTipoSugerencia(ConfirmacionIARequest.TipoSugerencia.SUGERENCIA);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));

            assertThatThrownBy(() -> iaService.confirmarSugerencia(1L, req))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("pendiente");
        }

        @Test @DisplayName("Error: solicitud sin sugerencia IA lanza ReglaNegocio")
        void confirmar_sinSugerenciaIA() {
            solicitud.setSugerenciaIa(null);
            ConfirmacionIARequest req = new ConfirmacionIARequest();
            req.setConfirmar(true);
            req.setTipoSugerencia(ConfirmacionIARequest.TipoSugerencia.SUGERENCIA);

            when(solicitudRepository.findByIdConHistorial(1L)).thenReturn(Optional.of(solicitud));

            assertThatThrownBy(() -> iaService.confirmarSugerencia(1L, req))
                    .isInstanceOf(ReglaNegocioException.class);
        }
    }
}
