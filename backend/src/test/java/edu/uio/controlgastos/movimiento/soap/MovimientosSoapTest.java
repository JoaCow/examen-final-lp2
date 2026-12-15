package edu.uio.controlgastos.movimiento.soap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.categoria.model.TipoMovimiento;
import edu.uio.controlgastos.movimiento.dto.FiltroMovimientos;
import edu.uio.controlgastos.movimiento.dto.MovimientoRequest;
import edu.uio.controlgastos.movimiento.dto.MovimientoResponse;
import edu.uio.controlgastos.movimiento.service.MovimientoService;
import edu.uio.controlgastos.shared.response.Pagina;
import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.soap.SoapApi;
import jakarta.validation.Validation;
import jakarta.xml.soap.SOAPFault;
import jakarta.xml.ws.WebServiceContext;
import jakarta.xml.ws.handler.MessageContext;
import jakarta.xml.ws.soap.SOAPFaultException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Pruebas del servicio SOAP sin levantar Tomcat ni Metro: se llama a los métodos de
 * {@link MovimientosSoap} con un {@link WebServiceContext} simulado que trae la petición HTTP.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovimientosSoapTest {

    private static final String TOKEN = "token-soap";
    private static final UsuarioAutenticado USUARIO = new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO);
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 1);
    private static final MovimientoResponse ALMUERZO = new MovimientoResponse(
            5L, new BigDecimal("3.50"), FECHA, "Almuerzo", TipoMovimiento.GASTO, 1L, "Comida");

    @Mock
    private MovimientoService service;

    @Mock
    private ValidadorSesiones sesiones;

    @Mock
    private WebServiceContext contexto;

    @Mock
    private MessageContext mensaje;

    private final MockHttpServletRequest peticion = new MockHttpServletRequest("POST", MovimientosSoap.RUTA);
    private MovimientosSoap soap;

    @BeforeEach
    void configurar() {
        soap = new MovimientosSoap(service, sesiones, Validation.buildDefaultValidatorFactory().getValidator());
        // Lo que Metro hace en cada petición: entregar el contexto con la petición HTTP.
        ReflectionTestUtils.setField(soap, "contexto", contexto);
        when(contexto.getMessageContext()).thenReturn(mensaje);
        when(mensaje.get(MessageContext.SERVLET_REQUEST)).thenReturn(peticion);
        when(sesiones.validar(TOKEN)).thenReturn(USUARIO);
        peticion.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
    }

    @Test
    void registrarGuardaElLoteDelUsuarioYDevuelveLosIds() {
        MovimientoResponse cafe = new MovimientoResponse(
                6L, new BigDecimal("1.25"), FECHA, "Café", TipoMovimiento.GASTO, 1L, "Comida");
        when(service.crearVarios(any(), anyList())).thenReturn(List.of(ALMUERZO, cafe));

        ResultadoLoteSoap resultado = soap.registrarMovimientos(List.of(
                new MovimientoSoapEntrada(new BigDecimal("3.50"), FECHA, "Almuerzo", 1L),
                new MovimientoSoapEntrada(new BigDecimal("1.25"), FECHA, "Café", 1L)));

        assertThat(resultado.getRegistrados()).isEqualTo(2);
        assertThat(resultado.getIds()).containsExactly(5L, 6L);
        verify(service).crearVarios(USUARIO.id(), List.of(
                new MovimientoRequest(new BigDecimal("3.50"), FECHA, "Almuerzo", 1L),
                new MovimientoRequest(new BigDecimal("1.25"), FECHA, "Café", 1L)));
    }

    @Test
    void sinTokenRespondeUnaFallaDelClienteConEstado401() {
        peticion.removeHeader(HttpHeaders.AUTHORIZATION);

        SOAPFaultException falla = catchThrowableOfType(SOAPFaultException.class,
                () -> soap.registrarMovimientos(List.of(new MovimientoSoapEntrada(BigDecimal.ONE, FECHA, null, 1L))));

        assertThat(falla.getFault().getFaultCodeAsQName().getLocalPart()).isEqualTo("Client");
        assertThat(falla.getFault().getFaultString()).isEqualTo("Inicia sesión para continuar");
        assertThat(estado(falla.getFault())).isEqualTo("401");
        verifyNoInteractions(service);
    }

    @Test
    void registrarJuntaLosErroresDeTodoElLoteConSuPosicion() {
        SOAPFaultException falla = catchThrowableOfType(SOAPFaultException.class, () -> soap.registrarMovimientos(List.of(
                new MovimientoSoapEntrada(BigDecimal.ONE, FECHA, null, 1L),
                new MovimientoSoapEntrada(new BigDecimal("-1"), FECHA.plusYears(5), null, null))));

        assertThat(estado(falla.getFault())).isEqualTo("400");
        assertThat(campos(falla.getFault())).containsOnlyKeys(
                "movimiento[1].monto", "movimiento[1].fecha", "movimiento[1].categoriaId");
        assertThat(campos(falla.getFault())).containsEntry("movimiento[1].monto", "El monto debe ser mayor que cero");
        verifyNoInteractions(service);
    }

    @Test
    void buscarConvierteLosFiltrosYUsaLosValoresPorDefecto() {
        FiltroMovimientos filtro = new FiltroMovimientos("almuerzo", TipoMovimiento.GASTO, 1L, FECHA, FECHA.plusDays(30));
        when(service.buscar(USUARIO.id(), filtro, "monto", 0, 10)).thenReturn(Pagina.de(List.of(ALMUERZO), 0, 10, 1));

        PaginaMovimientosSoap pagina = soap.buscarMovimientos(
                "almuerzo", "GASTO", "1", "2026-12-01", "2026-12-31", "monto", null, null);

        assertThat(pagina.getTotalElementos()).isEqualTo(1);
        assertThat(pagina.getMovimientos()).extracting(MovimientoSoapSalida::getCategoriaNombre).containsExactly("Comida");
    }

    @Test
    void buscarConUnTipoOUnaFechaMalEscritosRespondeEstado400() {
        SOAPFaultException tipo = catchThrowableOfType(SOAPFaultException.class,
                () -> soap.buscarMovimientos(null, "OTRO", null, null, null, null, null, null));
        SOAPFaultException fecha = catchThrowableOfType(SOAPFaultException.class,
                () -> soap.buscarMovimientos(null, null, null, "01/12/2026", null, null, null, null));

        assertThat(tipo.getFault().getFaultString()).isEqualTo("El valor 'OTRO' no es válido para 'tipo'");
        assertThat(estado(fecha.getFault())).isEqualTo("400");
        verifyNoInteractions(service);
    }

    @Test
    void unErrorInesperadoNoMuestraDetallesInternos() {
        when(service.buscar(any(), any(), any(), any(Integer.class), any(Integer.class)))
                .thenThrow(new IllegalStateException("conexión perdida con la base"));

        SOAPFaultException falla = catchThrowableOfType(SOAPFaultException.class,
                () -> soap.buscarMovimientos(null, null, null, null, null, null, null, null));

        assertThat(falla.getFault().getFaultCodeAsQName().getLocalPart()).isEqualTo("Server");
        assertThat(falla.getFault().getFaultString()).isEqualTo("Ocurrió un error inesperado en el servidor");
        assertThat(estado(falla.getFault())).isEqualTo("500");
    }

    private static String estado(SOAPFault falla) {
        return falla.getDetail().getElementsByTagNameNS(SoapApi.ESPACIO_NOMBRES_FALLAS, "estado").item(0).getTextContent();
    }

    private static Map<String, String> campos(SOAPFault falla) {
        NodeList nodos = falla.getDetail().getElementsByTagNameNS(SoapApi.ESPACIO_NOMBRES_FALLAS, "campo");
        Map<String, String> campos = new LinkedHashMap<>();
        for (int i = 0; i < nodos.getLength(); i++) {
            Element campo = (Element) nodos.item(i);
            campos.put(campo.getAttribute("nombre"), campo.getTextContent());
        }
        return campos;
    }
}
