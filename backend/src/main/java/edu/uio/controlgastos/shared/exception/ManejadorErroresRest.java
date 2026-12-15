package edu.uio.controlgastos.shared.exception;

import edu.uio.controlgastos.shared.servlet.ServletApi;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Convierte las excepciones de los {@code @RestController} en el código HTTP y el JSON
 * {@link RespuestaError} que corresponden: el mismo formato que {@link ServletApi} usa en los servlets.
 */
@RestControllerAdvice
public class ManejadorErroresRest {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErroresRest.class);

    /** Falló Bean Validation ({@code @Valid}): 400 con un mensaje por campo. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaError> datosInvalidos(MethodArgumentNotValidException e, HttpServletRequest peticion) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getFieldErrors().forEach(error -> campos.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return responder(HttpStatus.BAD_REQUEST, ServletApi.MENSAJE_VALIDACION, campos, peticion);
    }

    @ExceptionHandler(DatosInvalidosException.class)
    public ResponseEntity<RespuestaError> datosInvalidos(DatosInvalidosException e, HttpServletRequest peticion) {
        return responder(HttpStatus.BAD_REQUEST, e.getMessage(), e.getCampos(), peticion);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<RespuestaError> jsonInvalido(HttpServletRequest peticion) {
        return responder(HttpStatus.BAD_REQUEST, ServletApi.MENSAJE_JSON_INVALIDO, Map.of(), peticion);
    }

    /** Por ejemplo, {@code /asignaciones/abc}: el id no es un número. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<RespuestaError> parametroInvalido(
            MethodArgumentTypeMismatchException e, HttpServletRequest peticion) {
        String mensaje = "El valor '%s' no es válido para '%s'".formatted(e.getValue(), e.getName());
        return responder(HttpStatus.BAD_REQUEST, mensaje, Map.of(), peticion);
    }

    @ExceptionHandler(NoAutenticadoException.class)
    public ResponseEntity<RespuestaError> noAutenticado(NoAutenticadoException e, HttpServletRequest peticion) {
        return responder(HttpStatus.UNAUTHORIZED, e.getMessage(), Map.of(), peticion);
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<RespuestaError> accesoDenegado(AccesoDenegadoException e, HttpServletRequest peticion) {
        return responder(HttpStatus.FORBIDDEN, e.getMessage(), Map.of(), peticion);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<RespuestaError> noEncontrado(RecursoNoEncontradoException e, HttpServletRequest peticion) {
        return responder(HttpStatus.NOT_FOUND, e.getMessage(), Map.of(), peticion);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<RespuestaError> rutaInexistente(HttpServletRequest peticion) {
        return responder(HttpStatus.NOT_FOUND, "La ruta no existe", Map.of(), peticion);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<RespuestaError> metodoNoPermitido(
            HttpRequestMethodNotSupportedException e, HttpServletRequest peticion) {
        return responder(HttpStatus.METHOD_NOT_ALLOWED,
                "El método %s no está permitido en esta ruta".formatted(e.getMethod()), Map.of(), peticion);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<RespuestaError> tipoNoSoportado(HttpServletRequest peticion) {
        return responder(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Envía el cuerpo como application/json", Map.of(), peticion);
    }

    /** Regla de negocio: ruta llena o código repetido. */
    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<RespuestaError> conflicto(ConflictoException e, HttpServletRequest peticion) {
        return responder(HttpStatus.CONFLICT, e.getMessage(), Map.of(), peticion);
    }

    /** Última barrera: UNIQUE, FK o CHECK de PostgreSQL responde 409 y no 500. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<RespuestaError> conflictoEnLaBase(HttpServletRequest peticion) {
        return responder(HttpStatus.CONFLICT, ServletApi.MENSAJE_CONFLICTO_BD, Map.of(), peticion);
    }

    /** Un error no previsto: completo en el log, sin detalles para el cliente. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaError> inesperado(Exception e, HttpServletRequest peticion) {
        LOG.error("Error no controlado en {} {}", peticion.getMethod(), peticion.getRequestURI(), e);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, ServletApi.MENSAJE_ERROR_INTERNO, Map.of(), peticion);
    }

    private static ResponseEntity<RespuestaError> responder(
            HttpStatus estado, String mensaje, Map<String, String> campos, HttpServletRequest peticion) {
        return ResponseEntity.status(estado).body(new RespuestaError(
                estado.value(), estado.getReasonPhrase(), mensaje, campos, peticion.getRequestURI(), Instant.now()));
    }
}
