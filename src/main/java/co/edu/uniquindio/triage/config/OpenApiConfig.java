package co.edu.uniquindio.triage.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "Sistema de Triage y Gestión de Solicitudes Académicas",
        version = "1.1.0",
        description = "API REST para la gestión integral de solicitudes académicas. " +
                      "Permite registrar, clasificar, priorizar, asignar responsables, " +
                      "gestionar el ciclo de vida y mantener trazabilidad auditable de cada solicitud."
    )
)
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT"
)
public class OpenApiConfig {
}
