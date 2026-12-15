package edu.uio.controlgastos.shared.soap;

import edu.uio.controlgastos.shared.exception.AccesoDenegadoException;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.exception.RecursoNoEncontradoException;
import edu.uio.controlgastos.shared.exception.SolicitudInvalidaException;
import edu.uio.controlgastos.shared.seguridad.TokenBearer;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.xml.soap.Detail;
import jakarta.xml.soap.SOAPConstants;
import jakarta.xml.soap.SOAPElement;
import jakarta.xml.soap.SOAPException;
import jakarta.xml.soap.SOAPFactory;
import jakarta.xml.soap.SOAPFault;
import jakarta.xml.ws.WebServiceContext;
import jakarta.xml.ws.handler.MessageContext;
import jakarta.xml.ws.soap.SOAPFaultException;
import java.util.Map;
import java.util.function.Supplier;
import javax.xml.namespace.QName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/**
 * Lo que comparten los servicios SOAP, igual que {@link ServletApi} para los servlets:
 * <ul>
 *   <li><b>Sesión:</b> {@link #autenticar} lee {@code Authorization: Bearer} de la petición HTTP
 *       que trae el sobre SOAP (el mismo token que usa la API JSON).</li>
 *   <li><b>Errores:</b> {@link #atender} convierte las excepciones del negocio en un
 *       <i>SOAP Fault</i>. En SOAP 1.1 todo error viaja con HTTP 500; para que el cliente sepa qué
 *       pasó, el {@code detail} lleva el código HTTP equivalente (400, 401, 403, 404, 409) y los
 *       errores por campo.</li>
 * </ul>
 */
public final class SoapApi {

    /** Espacio de nombres del {@code detail} de las fallas. */
    public static final String ESPACIO_NOMBRES_FALLAS = "http://controlgastos.uio.edu/fallas";
    private static final Logger LOG = LoggerFactory.getLogger(SoapApi.class);
    /** "Client" = el error es de la petición; "Server" = falló el servidor (códigos de SOAP 1.1). */
    private static final QName CODIGO_CLIENTE = new QName(SOAPConstants.URI_NS_SOAP_1_1_ENVELOPE, "Client");
    private static final QName CODIGO_SERVIDOR = new QName(SOAPConstants.URI_NS_SOAP_1_1_ENVELOPE, "Server");

    private SoapApi() {
    }

    /** El usuario dueño del token; si falta o venció, lanza {@link NoAutenticadoException}. */
    public static UsuarioAutenticado autenticar(WebServiceContext contexto, ValidadorSesiones sesiones) {
        HttpServletRequest peticion =
                (HttpServletRequest) contexto.getMessageContext().get(MessageContext.SERVLET_REQUEST);
        String token = TokenBearer.extraer(peticion.getHeader(HttpHeaders.AUTHORIZATION))
                .orElseThrow(() -> new NoAutenticadoException(ServletApi.MENSAJE_SIN_SESION));
        return sesiones.validar(token);
    }

    /**
     * Ejecuta la operación y traduce sus excepciones a un SOAP Fault. Un error no previsto se
     * registra completo en el log, pero al cliente solo le llega un mensaje genérico.
     */
    public static <T> T atender(Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (DatosInvalidosException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.BAD_REQUEST, e.getMessage(), e.getCampos());
        } catch (SolicitudInvalidaException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.BAD_REQUEST, e.getMessage(), Map.of());
        } catch (NoAutenticadoException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.UNAUTHORIZED, e.getMessage(), Map.of());
        } catch (AccesoDenegadoException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.FORBIDDEN, e.getMessage(), Map.of());
        } catch (RecursoNoEncontradoException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.NOT_FOUND, e.getMessage(), Map.of());
        } catch (ConflictoException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.CONFLICT, e.getMessage(), Map.of());
        } catch (DataIntegrityViolationException e) {
            throw falla(CODIGO_CLIENTE, HttpStatus.CONFLICT, ServletApi.MENSAJE_CONFLICTO_BD, Map.of());
        } catch (RuntimeException e) {
            LOG.error("Error no controlado en una operación SOAP", e);
            throw falla(CODIGO_SERVIDOR, HttpStatus.INTERNAL_SERVER_ERROR, ServletApi.MENSAJE_ERROR_INTERNO, Map.of());
        }
    }

    /**
     * Arma la falla. Ejemplo del {@code detail}:
     * {@code <falla><estado>400</estado><campo nombre="movimiento[0].monto">El monto…</campo></falla>}
     */
    static SOAPFaultException falla(QName codigo, HttpStatus estado, String mensaje, Map<String, String> campos) {
        try {
            SOAPFault falla = SOAPFactory.newInstance().createFault(mensaje, codigo);
            Detail detalle = falla.addDetail();
            SOAPElement contenido = detalle.addDetailEntry(new QName(ESPACIO_NOMBRES_FALLAS, "falla"));
            contenido.addChildElement(new QName(ESPACIO_NOMBRES_FALLAS, "estado")).addTextNode(String.valueOf(estado.value()));
            for (Map.Entry<String, String> campo : campos.entrySet()) {
                contenido.addChildElement(new QName(ESPACIO_NOMBRES_FALLAS, "campo"))
                        .addAttribute(new QName("nombre"), campo.getKey())
                        .addTextNode(campo.getValue());
            }
            return new SOAPFaultException(falla);
        } catch (SOAPException e) {
            throw new IllegalStateException("No se pudo armar la falla SOAP", e);
        }
    }
}
