package edu.uio.controlgastos.shared.exception;

/**
 * Se lanza cuando el usuario inició sesión pero su rol no le permite la acción.
 * La base de los servlets ({@code ServletApi}) la convierte en una respuesta HTTP 403.
 * Diferencia con {@link NoAutenticadoException} (401): ahí todavía no se sabe quién es.
 */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
