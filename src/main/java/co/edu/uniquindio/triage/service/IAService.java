package co.edu.uniquindio.triage.service;

import co.edu.uniquindio.triage.dto.request.ConfirmacionIARequest;
import co.edu.uniquindio.triage.dto.request.SugerenciaIARequest;
import co.edu.uniquindio.triage.dto.response.SolicitudResponse;

import java.util.Map;

public interface IAService {
    Map<String, String> generarResumen(Long solicitudId);
    Map<String, String> generarSugerencia(SugerenciaIARequest request);
    SolicitudResponse confirmarSugerencia(Long solicitudId, ConfirmacionIARequest request);
}
