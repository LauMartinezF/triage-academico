package co.edu.uniquindio.triage.exception;

public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException(String recurso, Object id) {
        super(recurso + " no encontrado con id: " + id);
    }
    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
