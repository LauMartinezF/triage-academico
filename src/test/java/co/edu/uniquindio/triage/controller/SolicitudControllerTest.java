package co.edu.uniquindio.triage.controller;

import co.edu.uniquindio.triage.domain.enums.*;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;
import co.edu.uniquindio.triage.service.IAService;
import co.edu.uniquindio.triage.service.SolicitudService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SolicitudController.class)
@ActiveProfiles("test")
@DisplayName("SolicitudController — pruebas de endpoints HTTP")
class SolicitudControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean SolicitudService solicitudService;
    @MockBean IAService iaService;
    @MockBean co.edu.uniquindio.triage.config.JwtUtils jwtUtils;

    private SolicitudResponse solicitudMock() {
        return SolicitudResponse.builder()
                .id(1L)
                .descripcion("Quiero homologar materias de otra universidad")
                .tipoSolicitud(TipoSolicitud.HOMOLOGACION)
                .canalOrigen(CanalOrigen.CORREO)
                .estadoSolicitud(EstadoSolicitud.REGISTRADA)
                .solicitanteId(1L)
                .solicitanteNombre("Ana")
                .fechaRegistro(LocalDateTime.now())
                .historia(List.of())
                .build();
    }

    @Test
    @DisplayName("GET /solicitudes debe retornar 200 con lista")
    @WithMockUser(roles = "ESTUDIANTE")
    void listar_retorna200() throws Exception {
        when(solicitudService.listar(any(), any(), any(), any(), any()))
                .thenReturn(List.of(solicitudMock()));

        mockMvc.perform(get("/solicitudes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].estadoSolicitud").value("REGISTRADA"));
    }

    @Test
    @DisplayName("GET /solicitudes/{id} debe retornar 200 con la solicitud")
    @WithMockUser(roles = "ESTUDIANTE")
    void obtenerPorId_retorna200() throws Exception {
        when(solicitudService.obtenerPorId(1L)).thenReturn(solicitudMock());

        mockMvc.perform(get("/solicitudes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.tipoSolicitud").value("HOMOLOGACION"));
    }

    @Test
    @DisplayName("GET /solicitudes/{id} debe retornar 401 sin autenticación")
    void obtenerPorId_sinAuth_retorna401() throws Exception {
        mockMvc.perform(get("/solicitudes/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /solicitudes/ia/sugerencia debe retornar 200 con sugerencia")
    @WithMockUser(roles = "GESTOR_SOLICITUDES")
    void sugerenciaIA_retorna200() throws Exception {
        when(iaService.generarSugerencia(any())).thenReturn(Map.of(
                "tipoSugerido", "HOMOLOGACION",
                "prioridadSugerida", "MEDIA",
                "justificacionPrioridad", "Prioridad estándar"
        ));

        String body = """
                { "descripcion": "Necesito homologar materias de otra institución" }
                """;

        mockMvc.perform(post("/solicitudes/ia/sugerencia")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoSugerido").value("HOMOLOGACION"));
    }
}
