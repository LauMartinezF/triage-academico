package co.edu.uniquindio.triage.domain;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * Tests del Aggregate Root SolicitudAcademica.
 * Cubre toda la lógica de dominio: ciclo de vida, validaciones y métodos de negocio.
 * No requiere Spring ni base de datos — son tests unitarios puros.
 */
@DisplayName("SolicitudAcademica — lógica de dominio")
class SolicitudAcademicaTest {

    private Usuario estudiante;
    private Usuario gestor;
    private SolicitudAcademica solicitud;

    @BeforeEach
    void setUp() {
        estudiante = Usuario.builder()
                .id(1L).nombre("Laura").cedula("111")
                .email("laura@test.co").rol(Rol.ESTUDIANTE)
                .estado(EstadoUsuario.ACTIVO).build();

        gestor = Usuario.builder()
                .id(2L).nombre("Carlos").cedula("222")
                .email("carlos@test.co").rol(Rol.GESTOR_SOLICITUDES)
                .estado(EstadoUsuario.ACTIVO).build();

        solicitud = SolicitudAcademica.builder()
                .id(1L)
                .descripcion("Necesito homologar materias de otra universidad")
                .canalOrigen(CanalOrigen.CORREO)
                .tipoSolicitud(TipoSolicitud.HOMOLOGACION)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitante(estudiante)
                .build();
    }

    // ─── RF-02: Clasificación ─────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-02 — clasificar()")
    class ClasificarTest {

        @Test
        @DisplayName("Exitoso: clasifica desde REGISTRADA y asigna responsable")
        void clasificar_exitoso() {
            solicitud.clasificar(TipoSolicitud.HOMOLOGACION, gestor, "Revisada");

            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.CLASIFICADA);
            assertThat(solicitud.getResponsable()).isEqualTo(gestor);
            assertThat(solicitud.getTipoSolicitud()).isEqualTo(TipoSolicitud.HOMOLOGACION);
        }

        @Test
        @DisplayName("Error: no se puede clasificar si no está REGISTRADA")
        void clasificar_estadoInvalido() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.EN_ATENCION);

            assertThatThrownBy(() ->
                    solicitud.clasificar(TipoSolicitud.HOMOLOGACION, gestor, "obs"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("REGISTRADA");
        }
    }

    // ─── RF-03: Prioridad ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-03 — asignarPrioridad()")
    class PrioridadTest {

        @BeforeEach
        void clasificarPrimero() {
            solicitud.clasificar(TipoSolicitud.HOMOLOGACION, gestor, "ok");
        }

        @Test
        @DisplayName("Exitoso: asigna prioridad con justificación en estado CLASIFICADA")
        void asignarPrioridad_exitoso() {
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.ALTA)
                    .justificacion("Fecha límite próxima de matrícula")
                    .build();

            solicitud.asignarPrioridad(p);

            assertThat(solicitud.getPrioridad()).isNotNull();
            assertThat(solicitud.getPrioridad().getTipoPrioridad()).isEqualTo(TipoPrioridad.ALTA);
        }

        @Test
        @DisplayName("Error: prioridad sin justificación no es válida")
        void asignarPrioridad_sinJustificacion() {
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.ALTA)
                    .justificacion("")
                    .build();

            assertThatThrownBy(() -> solicitud.asignarPrioridad(p))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Error: no se puede priorizar en estado REGISTRADA")
        void asignarPrioridad_estadoRegistrada() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.REGISTRADA);
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.MEDIA)
                    .justificacion("Justificación válida")
                    .build();

            assertThatThrownBy(() -> solicitud.asignarPrioridad(p))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("Error: no se puede priorizar en estado CERRADA")
        void asignarPrioridad_estadoCerrada() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CERRADA);
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.BAJA)
                    .justificacion("Justificación válida")
                    .build();

            assertThatThrownBy(() -> solicitud.asignarPrioridad(p))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ─── RF-04: Ciclo de vida / máquina de estados ────────────────────────────

    @Nested
    @DisplayName("RF-04 — cambiarEstado() — máquina de estados")
    class CicloVidaTest {

        @Test
        @DisplayName("Exitoso: REGISTRADA → CLASIFICADA")
        void transicion_registradaAClasificada() {
            solicitud.cambiarEstado(EstadoSolicitud.CLASIFICADA, gestor, "ok");
            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.CLASIFICADA);
        }

        @Test
        @DisplayName("Exitoso: CLASIFICADA → EN_ATENCION")
        void transicion_clasificadaAEnAtencion() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            solicitud.setResponsable(gestor);
            solicitud.cambiarEstado(EstadoSolicitud.EN_ATENCION, gestor, "ok");
            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.EN_ATENCION);
        }

        @Test
        @DisplayName("Exitoso: EN_ATENCION → ATENDIDA")
        void transicion_enAtencionAAtendida() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.EN_ATENCION);
            solicitud.setResponsable(gestor);
            solicitud.cambiarEstado(EstadoSolicitud.ATENDIDA, gestor, "ok");
            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.ATENDIDA);
        }

        @Test
        @DisplayName("Exitoso: ATENDIDA → CERRADA")
        void transicion_atendidaACerrada() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            solicitud.setResponsable(gestor);
            solicitud.cambiarEstado(EstadoSolicitud.CERRADA, gestor, "ok");
            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.CERRADA);
        }

        @Test
        @DisplayName("Error: saltar de REGISTRADA directamente a EN_ATENCION")
        void transicion_invalida_saltarEstados() {
            assertThatThrownBy(() ->
                    solicitud.cambiarEstado(EstadoSolicitud.EN_ATENCION, gestor, "ok"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("invalida");
        }

        @Test
        @DisplayName("Error: retroceder de ATENDIDA a CLASIFICADA")
        void transicion_invalida_retroceder() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            assertThatThrownBy(() ->
                    solicitud.cambiarEstado(EstadoSolicitud.CLASIFICADA, gestor, "ok"))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("Error: transición desde CERRADA no permitida")
        void transicion_desdeCerrada() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CERRADA);
            assertThatThrownBy(() ->
                    solicitud.cambiarEstado(EstadoSolicitud.ATENDIDA, gestor, "ok"))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ─── RF-05: Asignación de responsable ────────────────────────────────────

    @Nested
    @DisplayName("RF-05 — asignarResponsable()")
    class AsignarResponsableTest {

        @Test
        @DisplayName("Exitoso: asigna responsable en solicitud CLASIFICADA")
        void asignar_exitoso() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            solicitud.asignarResponsable(gestor);
            assertThat(solicitud.getResponsable()).isEqualTo(gestor);
        }

        @Test
        @DisplayName("Error: no se puede asignar responsable a solicitud CERRADA")
        void asignar_solicitudCerrada() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CERRADA);
            assertThatThrownBy(() -> solicitud.asignarResponsable(gestor))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("cerrada");
        }
    }

    // ─── RF-08: Cierre ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-08 — validarCierre() y cerrar()")
    class CierreTest {

        @Test
        @DisplayName("validarCierre() retorna true cuando está ATENDIDA con responsable")
        void validarCierre_condicionesCumplidas() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            solicitud.setResponsable(gestor);
            assertThat(solicitud.validarCierre()).isTrue();
        }

        @Test
        @DisplayName("validarCierre() retorna false si no está ATENDIDA")
        void validarCierre_estadoIncorrecto() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.EN_ATENCION);
            solicitud.setResponsable(gestor);
            assertThat(solicitud.validarCierre()).isFalse();
        }

        @Test
        @DisplayName("validarCierre() retorna false si no tiene responsable")
        void validarCierre_sinResponsable() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            assertThat(solicitud.validarCierre()).isFalse();
        }

        @Test
        @DisplayName("Exitoso: cerrar con observación válida desde ATENDIDA")
        void cerrar_exitoso() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            solicitud.setResponsable(gestor);
            solicitud.cerrar("Solicitud atendida satisfactoriamente.", gestor);
            assertThat(solicitud.getEstadoSolicitud()).isEqualTo(EstadoSolicitud.CERRADA);
        }

        @Test
        @DisplayName("Error: cerrar sin observación lanza excepción")
        void cerrar_sinObservacion() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.ATENDIDA);
            solicitud.setResponsable(gestor);
            assertThatThrownBy(() -> solicitud.cerrar("", gestor))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("observacion");
        }

        @Test
        @DisplayName("Error: cerrar desde estado incorrecto lanza excepción")
        void cerrar_estadoIncorrecto() {
            solicitud.setEstadoSolicitud(EstadoSolicitud.CLASIFICADA);
            solicitud.setResponsable(gestor);
            assertThatThrownBy(() -> solicitud.cerrar("obs válida", gestor))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ─── RF-06: Historial ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("RF-06 — agregarHistorial()")
    class HistorialTest {

        @Test
        @DisplayName("Exitoso: agrega entrada al historial con relación bidireccional")
        void agregarHistorial_relacionBidireccional() {
            HistorialSolicitud h = HistorialSolicitud.builder()
                    .accion(AccionHistorial.CREACION)
                    .observaciones("Solicitud creada")
                    .build();

            solicitud.agregarHistorial(h);

            assertThat(solicitud.getHistoria()).hasSize(1);
            assertThat(h.getSolicitud()).isEqualTo(solicitud);
        }

        @Test
        @DisplayName("Exitoso: múltiples entradas en historial mantienen orden")
        void agregarHistorial_multiplesEntradas() {
            solicitud.agregarHistorial(HistorialSolicitud.builder()
                    .accion(AccionHistorial.CREACION).observaciones("Creada").build());
            solicitud.agregarHistorial(HistorialSolicitud.builder()
                    .accion(AccionHistorial.CLASIFICACION).observaciones("Clasificada").build());

            assertThat(solicitud.getHistoria()).hasSize(2);
        }
    }

    // ─── Value Object Prioridad ───────────────────────────────────────────────

    @Nested
    @DisplayName("Prioridad — esValida()")
    class PrioridadValueObjectTest {

        @Test
        @DisplayName("esValida() retorna true con tipo y justificación")
        void esValida_conDatos() {
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.ALTA)
                    .justificacion("Urgente por fechas académicas")
                    .build();
            assertThat(p.esValida()).isTrue();
        }

        @Test
        @DisplayName("esValida() retorna false sin tipo")
        void esValida_sinTipo() {
            Prioridad p = Prioridad.builder()
                    .justificacion("tiene justificación pero no tipo")
                    .build();
            assertThat(p.esValida()).isFalse();
        }

        @Test
        @DisplayName("esValida() retorna false con justificación en blanco")
        void esValida_justificacionBlanca() {
            Prioridad p = Prioridad.builder()
                    .tipoPrioridad(TipoPrioridad.MEDIA)
                    .justificacion("   ")
                    .build();
            assertThat(p.esValida()).isFalse();
        }
    }
}
