package edu.uio.controlgastos.shared.exception;

/**
 * Se lanza cuando se pide un recurso (categoría, movimiento...) que no existe.
 * La base de los servlets ({@code ServletApi}) la convierte en una respuesta HTTP 404.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String recurso, Long id) {
        super("No existe %s con id %d".formatted(recurso, id));
    }

    public RecursoNoEncontradoException(String recurso, String codigo) {
        super("No existe %s con código %s".formatted(recurso, codigo));
    }
}
