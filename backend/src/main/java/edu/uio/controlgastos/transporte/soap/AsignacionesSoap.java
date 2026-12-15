package edu.uio.controlgastos.transporte.soap;

import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import edu.uio.controlgastos.shared.soap.SoapApi;
import edu.uio.controlgastos.shared.util.Textos;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import jakarta.annotation.Resource;
import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.xml.ws.WebServiceContext;
import java.util.Map;

/**
 * Servicio SOAP de consulta (JAX-WS). Se publica en {@value #RUTA} y su contrato está en
 * {@code /ws/asignaciones?wsdl}. Exige {@code Authorization: Bearer <token>} y llama al mismo
 * {@link AsignacionService} que la API REST; los errores salen como SOAP Fault (ver {@link SoapApi}).
 */
@WebService(serviceName = "AsignacionesService", portName = "AsignacionesPort",
        targetNamespace = AsignacionesSoap.ESPACIO_NOMBRES)
public class AsignacionesSoap {

    public static final String RUTA = "/ws/asignaciones";
    public static final String ESPACIO_NOMBRES = "http://controlgastos.uio.edu/asignaciones";

    private final AsignacionService service;
    private final ValidadorSesiones sesiones;

    /** Lo inyecta Metro en cada petición; da acceso a la cabecera Authorization. */
    @Resource
    private WebServiceContext contexto;

    public AsignacionesSoap(AsignacionService service, ValidadorSesiones sesiones) {
        this.service = service;
        this.sesiones = sesiones;
    }

    /** Devuelve la asignación con ese código; si no existe, un SOAP Fault con estado 404. */
    @WebMethod
    @WebResult(name = "asignacion")
    public AsignacionSoapSalida consultarAsignacionPorCodigo(@WebParam(name = "codigo") String codigo) {
        return SoapApi.atender(() -> {
            SoapApi.autenticar(contexto, sesiones);
            String limpio = Textos.limpiar(codigo);
            if (limpio == null) {
                throw new DatosInvalidosException(
                        ServletApi.MENSAJE_VALIDACION, Map.of("codigo", "El código es obligatorio"));
            }
            return AsignacionSoapSalida.de(service.obtenerPorCodigo(limpio));
        });
    }
}
