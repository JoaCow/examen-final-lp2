package edu.uio.controlgastos.gastofijo.controller;

import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.TOKEN;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conJson;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conToken;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.cuerpo;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.ejecutar;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.herramientas;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.peticion;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.gastofijo.dto.GastoFijoRequest;
import edu.uio.controlgastos.gastofijo.dto.GastoFijoResponse;
import edu.uio.controlgastos.gastofijo.dto.ResumenGastosFijosResponse;
import edu.uio.controlgastos.gastofijo.exception.GastoFijoNoEncontradoException;
import edu.uio.controlgastos.gastofijo.model.Frecuencia;
import edu.uio.controlgastos.gastofijo.model.MedioPago;
import edu.uio.controlgastos.gastofijo.service.GastoFijoService;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/** Pruebas del servlet de gastos fijos: rutas, métodos, códigos HTTP, validación, errores y sesión. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GastoFijoServletTest {

    private static final String RUTA = GastoFijoServlet.RUTA;
    private static final UsuarioAutenticado USUARIO = new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO);
    private static final LocalDate FECHA_FUTURA = LocalDate.now().plusDays(10);
    private static final GastoFijoResponse ARRIENDO = new GastoFijoResponse(
            1L, "Arriendo", new BigDecimal("250.00"), Frecuencia.MENSUAL, MedioPago.TRANSFERENCIA, FECHA_FUTURA);

    @Mock
    private GastoFijoService service;

    @Mock
    private ValidadorSesiones validadorSesiones;

    private GastoFijoServlet servlet;

    @BeforeEach
    void configurar() {
        servlet = new GastoFijoServlet(herramientas(validadorSesiones), service);
        when(validadorSesiones.validar(TOKEN)).thenReturn(USUARIO);
    }

    private static MockHttpServletRequest pedir(String metodo, String resto) {
        return conToken(peticion(metodo, RUTA, resto));
    }

    @Test
    void sinTokenDevuelve401YNoLlegaAlServicio() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, peticion("GET", RUTA, ""));

        assertThat(respuesta.getStatus()).isEqualTo(401);
        verifyNoInteractions(service);
    }

    @Test
    void listarDevuelveLosGastosDelUsuarioConElTotal() throws Exception {
        when(service.listar(USUARIO.id())).thenReturn(List.of(ARRIENDO));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", ""));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getHeader(GastoFijoServlet.CABECERA_TOTAL)).isEqualTo("1");
        JsonNode cuerpo = cuerpo(respuesta);
        assertThat(cuerpo.get(0).get("nombre").asString()).isEqualTo("Arriendo");
        assertThat(cuerpo.get(0).get("medioPago").asString()).isEqualTo("TRANSFERENCIA");
    }

    @Test
    void resumenDevuelveLosTotalesYLosPagosProximos() throws Exception {
        when(service.resumen(USUARIO.id())).thenReturn(new ResumenGastosFijosResponse(
                new BigDecimal("3000.00"), new BigDecimal("250.00"), 7, List.of(ARRIENDO)));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", "/resumen"));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        JsonNode cuerpo = cuerpo(respuesta);
        assertThat(cuerpo.get("totalMensual").decimalValue()).isEqualByComparingTo("250.00");
        assertThat(cuerpo.get("porPagar").get(0).get("id").asLong()).isEqualTo(1L);
    }

    @Test
    void obtenerUnoQueNoExisteDevuelve404() throws Exception {
        when(service.obtener(USUARIO.id(), 99L)).thenThrow(new GastoFijoNoEncontradoException(99L));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", "/99"));

        assertThat(respuesta.getStatus()).isEqualTo(404);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("No existe el gasto fijo con id 99");
    }

    @Test
    void unIdQueNoEsNumeroDevuelve400() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", "/abc"));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        verifyNoInteractions(service);
    }

    @Test
    void crearDevuelve201ConLocation() throws Exception {
        when(service.crear(eq(USUARIO.id()), any(GastoFijoRequest.class))).thenReturn(ARRIENDO);

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(pedir("POST", ""), """
                {"nombre":"Arriendo","monto":250,"frecuencia":"MENSUAL",
                 "medioPago":"TRANSFERENCIA","proximoPago":"%s"}""".formatted(FECHA_FUTURA)));

        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat(respuesta.getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/1");
    }

    @Test
    void crearConDatosInvalidosDevuelve400ConLosCampos() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(pedir("POST", ""), """
                {"nombre":"","monto":-5,"proximoPago":"2020-01-01"}"""));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        JsonNode campos = cuerpo(respuesta).get("campos");
        assertThat(campos.has("nombre")).isTrue();
        assertThat(campos.get("monto").asString()).isEqualTo("El monto debe ser mayor que cero");
        assertThat(campos.has("frecuencia")).isTrue();
        assertThat(campos.has("medioPago")).isTrue();
        assertThat(campos.get("proximoPago").asString())
                .isEqualTo("La fecha del próximo pago no puede estar en el pasado");
        verifyNoInteractions(service);
    }

    @Test
    void crearConUnNombreRepetidoDevuelve409() throws Exception {
        when(service.crear(eq(USUARIO.id()), any(GastoFijoRequest.class)))
                .thenThrow(new ConflictoException("Ya existe un gasto fijo llamado 'Arriendo'"));

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(pedir("POST", ""), """
                {"nombre":"Arriendo","monto":250,"frecuencia":"MENSUAL",
                 "medioPago":"TRANSFERENCIA","proximoPago":"%s"}""".formatted(FECHA_FUTURA)));

        assertThat(respuesta.getStatus()).isEqualTo(409);
    }

    @Test
    void unMetodoNoPermitidoDevuelve405ConAllow() throws Exception {
        MockHttpServletResponse coleccion = ejecutar(servlet, pedir("DELETE", ""));
        MockHttpServletResponse elemento = ejecutar(servlet, pedir("POST", "/1"));

        assertThat(coleccion.getStatus()).isEqualTo(405);
        assertThat(coleccion.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET, POST");
        assertThat(elemento.getStatus()).isEqualTo(405);
        assertThat(elemento.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET");
    }
}
