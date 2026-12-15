package edu.uio.controlgastos.shared.servlet;

import edu.uio.controlgastos.shared.exception.AccesoDenegadoException;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.MetodoNoPermitidoException;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.exception.RecursoNoEncontradoException;
import edu.uio.controlgastos.shared.exception.RespuestaError;
import edu.uio.controlgastos.shared.exception.RutaNoEncontradaException;
import edu.uio.controlgastos.shared.exception.SolicitudInvalidaException;
import edu.uio.controlgastos.shared.exception.TipoContenidoNoSoportadoException;
import edu.uio.controlgastos.shared.seguridad.TokenBearer;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.core.JacksonException;

/**
 * Base de todos los servlets de la API. Resuelve una sola vez lo que se repetiría en cada uno:
 * <ul>
 *   <li><b>Errores:</b> {@link #service} atrapa las excepciones y las convierte en el código HTTP
 *       y el JSON {@link RespuestaError} que corresponden (400, 401, 403, 404, 405, 409, 415 o 500).</li>
 *   <li><b>Sesión:</b> {@link #autenticar} lee {@code Authorization: Bearer} y valida el token.</li>
 *   <li><b>Cuerpo:</b> {@link #leerJson} revisa el Content-Type, convierte el JSON y lo valida.</li>
 *   <li><b>Respuesta:</b> {@link #responder}, {@link #responderCreado} y {@link #responderSinContenido}.</li>
 * </ul>
 * Cada servlet hijo solo sobrescribe {@code doGet}, {@code doPost}, {@code doPut} o {@code doDelete}
 * y decide qué hacer según la {@link Ruta}. Si no sobrescribe un método, se responde 405.
 */
public abstract class ServletApi extends HttpServlet {

    private static final Logger LOG = LoggerFactory.getLogger(ServletApi.class);
    public static final String MENSAJE_VALIDACION = "Hay datos inválidos en la petición";
    public static final String MENSAJE_JSON_INVALIDO =
            "El cuerpo de la petición no es un JSON válido o tiene valores con formato incorrecto";
    public static final String MENSAJE_SIN_SESION = "Inicia sesión para continuar";
    public static final String MENSAJE_CONFLICTO_BD = "El dato choca con una regla de la base de datos (duplicado o en uso)";
    public static final String MENSAJE_ERROR_INTERNO = "Ocurrió un error inesperado en el servidor";
    private static final String CODIFICACION = "UTF-8";

    // HttpServlet es Serializable; estas dependencias no deben serializarse.
    private final transient HerramientasServlet herramientas;

    protected ServletApi(HerramientasServlet herramientas) {
        this.herramientas = herramientas;
    }

    /**
     * Punto de entrada de toda petición. {@code super.service} elige doGet, doPost, etc.
     * según el método HTTP; aquí se atrapan sus excepciones para responder siempre en JSON.
     */
    @Override
    protected final void service(HttpServletRequest peticion, HttpServletResponse respuesta)
            throws ServletException, IOException {
        try {
            super.service(peticion, respuesta);
        } catch (DatosInvalidosException e) {
            responderError(peticion, respuesta, HttpStatus.BAD_REQUEST, e.getMessage(), e.getCampos());
        } catch (SolicitudInvalidaException e) {
            responderError(peticion, respuesta, HttpStatus.BAD_REQUEST, e.getMessage(), Map.of());
        } catch (JacksonException e) {
            responderError(peticion, respuesta, HttpStatus.BAD_REQUEST, MENSAJE_JSON_INVALIDO, Map.of());
        } catch (NoAutenticadoException e) {
            responderError(peticion, respuesta, HttpStatus.UNAUTHORIZED, e.getMessage(), Map.of());
        } catch (AccesoDenegadoException e) {
            responderError(peticion, respuesta, HttpStatus.FORBIDDEN, e.getMessage(), Map.of());
        } catch (RecursoNoEncontradoException | RutaNoEncontradaException e) {
            responderError(peticion, respuesta, HttpStatus.NOT_FOUND, e.getMessage(), Map.of());
        } catch (MetodoNoPermitidoException e) {
            respuesta.setHeader(HttpHeaders.ALLOW, e.getMetodosPermitidos());
            responderError(peticion, respuesta, HttpStatus.METHOD_NOT_ALLOWED, e.getMessage(), Map.of());
        } catch (ConflictoException e) {
            responderError(peticion, respuesta, HttpStatus.CONFLICT, e.getMessage(), Map.of());
        } catch (DataIntegrityViolationException e) {
            // Última barrera: UNIQUE, FK o CHECK de PostgreSQL.
            responderError(peticion, respuesta, HttpStatus.CONFLICT, MENSAJE_CONFLICTO_BD, Map.of());
        } catch (TipoContenidoNoSoportadoException e) {
            responderError(peticion, respuesta, HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getMessage(), Map.of());
        } catch (RuntimeException e) {
            // Un error no previsto: se registra completo en el log, pero al cliente no se le muestran detalles.
            LOG.error("Error no controlado en {} {}", peticion.getMethod(), peticion.getRequestURI(), e);
            responderError(peticion, respuesta, HttpStatus.INTERNAL_SERVER_ERROR, MENSAJE_ERROR_INTERNO, Map.of());
        }
    }

    // Métodos que el servlet hijo no sobrescriba → 405 en JSON (HttpServlet respondería en HTML).
    @Override
    protected void doGet(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        throw metodoNoPermitido(peticion, Ruta.de(peticion.getRequestURI(), peticion.getPathInfo()));
    }

    @Override
    protected void doPost(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        throw metodoNoPermitido(peticion, Ruta.de(peticion.getRequestURI(), peticion.getPathInfo()));
    }

    @Override
    protected void doPut(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        throw metodoNoPermitido(peticion, Ruta.de(peticion.getRequestURI(), peticion.getPathInfo()));
    }

    @Override
    protected void doDelete(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        throw metodoNoPermitido(peticion, Ruta.de(peticion.getRequestURI(), peticion.getPathInfo()));
    }

    /** Qué métodos acepta cada ruta de este servlet (para la cabecera Allow del 405). */
    protected abstract String metodosPermitidos(Ruta ruta);

    protected final MetodoNoPermitidoException metodoNoPermitido(HttpServletRequest peticion, Ruta ruta) {
        return new MetodoNoPermitidoException(peticion.getMethod(), metodosPermitidos(ruta));
    }

    protected static Ruta ruta(HttpServletRequest peticion) {
        return Ruta.de(peticion.getRequestURI(), peticion.getPathInfo());
    }

    protected static ParametrosConsulta parametros(HttpServletRequest peticion) {
        return ParametrosConsulta.de(peticion);
    }

    /** El token de {@code Authorization: Bearer <token>}; sin él, 401. */
    protected static String token(HttpServletRequest peticion) {
        return TokenBearer.extraer(peticion.getHeader(HttpHeaders.AUTHORIZATION))
                .orElseThrow(() -> new NoAutenticadoException(MENSAJE_SIN_SESION));
    }

    /** El usuario dueño del token; si falta o venció, 401. */
    protected final UsuarioAutenticado autenticar(HttpServletRequest peticion) {
        return herramientas.sesiones().validar(token(peticion));
    }

    /**
     * Lee el cuerpo JSON como {@code tipo} y aplica sus validaciones (lo que en REST hacen
     * {@code @RequestBody} y {@code @Valid}).
     */
    protected final <T> T leerJson(HttpServletRequest peticion, Class<T> tipo) throws IOException {
        String tipoContenido = peticion.getContentType();
        if (tipoContenido == null || !tipoContenido.startsWith(MediaType.APPLICATION_JSON_VALUE)) {
            throw new TipoContenidoNoSoportadoException();
        }
        T datos = herramientas.json().readValue(peticion.getInputStream(), tipo);
        if (datos == null) {
            throw new SolicitudInvalidaException(MENSAJE_JSON_INVALIDO);
        }
        Map<String, String> errores = new LinkedHashMap<>();
        for (ConstraintViolation<T> violacion : herramientas.validador().validate(datos)) {
            errores.putIfAbsent(violacion.getPropertyPath().toString(), violacion.getMessage());
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(MENSAJE_VALIDACION, errores);
        }
        return datos;
    }

    /** Escribe el código de estado, la cabecera Content-Type y el cuerpo en JSON. */
    protected final void responder(HttpServletResponse respuesta, int estado, Object cuerpo) throws IOException {
        respuesta.setStatus(estado);
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding(CODIFICACION);
        herramientas.json().writeValue(respuesta.getOutputStream(), cuerpo);
    }

    /** 201 Created con la cabecera Location que indica dónde quedó el recurso nuevo. */
    protected final void responderCreado(HttpServletResponse respuesta, String ubicacion, Object cuerpo)
            throws IOException {
        respuesta.setHeader(HttpHeaders.LOCATION, ubicacion);
        responder(respuesta, HttpServletResponse.SC_CREATED, cuerpo);
    }

    /** 204 No Content: la operación salió bien y no hay nada que devolver. */
    protected static void responderSinContenido(HttpServletResponse respuesta) {
        respuesta.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private void responderError(
            HttpServletRequest peticion,
            HttpServletResponse respuesta,
            HttpStatus estado,
            String mensaje,
            Map<String, String> campos) throws IOException {
        if (respuesta.isCommitted()) {
            LOG.warn("No se pudo enviar el error {} porque la respuesta ya se había enviado", estado.value());
            return;
        }
        respuesta.resetBuffer();
        RespuestaError error = new RespuestaError(
                estado.value(), estado.getReasonPhrase(), mensaje, campos, peticion.getRequestURI(), Instant.now());
        responder(respuesta, estado.value(), error);
    }
}
