package edu.uio.controlgastos.movimiento.controller;

import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.TOKEN;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conJson;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conToken;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.cuerpo;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.ejecutar;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.herramientas;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.peticion;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.categoria.model.TipoMovimiento;
import edu.uio.controlgastos.movimiento.dto.FiltroMovimientos;
import edu.uio.controlgastos.movimiento.dto.MovimientoRequest;
import edu.uio.controlgastos.movimiento.dto.MovimientoResponse;
import edu.uio.controlgastos.movimiento.dto.ResumenResponse;
import edu.uio.controlgastos.movimiento.dto.TotalCategoriaResponse;
import edu.uio.controlgastos.movimiento.service.MovimientoService;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.exception.SolicitudInvalidaException;
import edu.uio.controlgastos.shared.response.Pagina;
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

/** Pruebas del servlet de movimientos: parámetros, paginación, resumen, códigos HTTP, validación y sesión. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MovimientoServletTest {

    private static final String RUTA = MovimientoServlet.RUTA;
    private static final UsuarioAutenticado USUARIO = new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO);
    private static final LocalDate FECHA = LocalDate.of(2026, 11, 17);
    private static final FiltroMovimientos SIN_FILTROS = new FiltroMovimientos(null, null, null, null, null);
    private static final MovimientoResponse ALMUERZO = new MovimientoResponse(
            5L, new BigDecimal("3.50"), FECHA, "Almuerzo", TipoMovimiento.GASTO, 1L, "Comida");

    @Mock
    private MovimientoService service;

    @Mock
    private ValidadorSesiones validadorSesiones;

    private MovimientoServlet servlet;

    @BeforeEach
    void configurar() {
        servlet = new MovimientoServlet(herramientas(validadorSesiones), service);
        when(validadorSesiones.validar(TOKEN)).thenReturn(USUARIO);
    }

    private static MockHttpServletRequest pedir(String metodo, String resto) {
        return conToken(peticion(metodo, RUTA, resto));
    }

    @Test
    void conUnTokenVencidoDevuelve401() throws Exception {
        when(validadorSesiones.validar("vencido")).thenThrow(new NoAutenticadoException("Tu sesión terminó"));
        MockHttpServletRequest peticion = peticion("GET", RUTA, "");
        peticion.addHeader(HttpHeaders.AUTHORIZATION, "Bearer vencido");

        MockHttpServletResponse respuesta = ejecutar(servlet, peticion);

        assertThat(respuesta.getStatus()).isEqualTo(401);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("Tu sesión terminó");
        verifyNoInteractions(service);
    }

    @Test
    void buscarSinParametrosUsaLaPrimeraPaginaDeDiezYEnviaLasCabeceras() throws Exception {
        when(service.buscar(USUARIO.id(), SIN_FILTROS, null, 0, 10)).thenReturn(Pagina.de(List.of(ALMUERZO), 0, 10, 1));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", ""));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getHeader(MovimientoServlet.CABECERA_TOTAL)).isEqualTo("1");
        assertThat(respuesta.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        JsonNode pagina = cuerpo(respuesta);
        assertThat(pagina.get("contenido").get(0).get("fecha").asString()).isEqualTo("2026-11-17");
        assertThat(pagina.get("contenido").get(0).get("monto").decimalValue()).isEqualByComparingTo("3.50");
        assertThat(pagina.get("totalPaginas").asInt()).isEqualTo(1);
        assertThat(pagina.has("map")).isFalse();
    }

    @Test
    void buscarPasaTodosLosFiltrosAlServicio() throws Exception {
        MockHttpServletRequest peticion = pedir("GET", "");
        peticion.addParameter("q", "almuerzo");
        peticion.addParameter("tipo", "GASTO");
        peticion.addParameter("categoriaId", "1");
        peticion.addParameter("desde", "2026-11-01");
        peticion.addParameter("hasta", "2026-11-30");
        peticion.addParameter("orden", "monto");
        peticion.addParameter("pagina", "2");
        peticion.addParameter("tamano", "5");
        FiltroMovimientos esperado = new FiltroMovimientos(
                "almuerzo", TipoMovimiento.GASTO, 1L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        when(service.buscar(USUARIO.id(), esperado, "monto", 2, 5)).thenReturn(Pagina.de(List.of(), 2, 5, 12));

        MockHttpServletResponse respuesta = ejecutar(servlet, peticion);

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getHeader(MovimientoServlet.CABECERA_TOTAL)).isEqualTo("12");
        verify(service).buscar(USUARIO.id(), esperado, "monto", 2, 5);
    }

    @Test
    void parametrosQueNoSonDelTipoCorrectoDevuelven400SinLlegarAlServicio() throws Exception {
        MockHttpServletRequest paginaTexto = pedir("GET", "");
        paginaTexto.addParameter("pagina", "abc");
        MockHttpServletRequest tipoInventado = pedir("GET", "");
        tipoInventado.addParameter("tipo", "AHORRO");
        MockHttpServletRequest fechaMal = pedir("GET", "");
        fechaMal.addParameter("desde", "17/11/2026");

        MockHttpServletResponse respuesta = ejecutar(servlet, paginaTexto);

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("El valor 'abc' no es válido para 'pagina'");
        assertThat(ejecutar(servlet, tipoInventado).getStatus()).isEqualTo(400);
        assertThat(ejecutar(servlet, fechaMal).getStatus()).isEqualTo(400);
        verifyNoInteractions(service);
    }

    @Test
    void unaReglaDelServicioIncumplidaDevuelve400() throws Exception {
        when(service.buscar(eq(USUARIO.id()), any(), any(), anyInt(), eq(500)))
                .thenThrow(new SolicitudInvalidaException("El tamaño de página debe estar entre 1 y 50"));
        MockHttpServletRequest peticion = pedir("GET", "");
        peticion.addParameter("tamano", "500");

        MockHttpServletResponse respuesta = ejecutar(servlet, peticion);

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("El tamaño de página debe estar entre 1 y 50");
    }

    @Test
    void resumenNoSeConfundeConUnIdYDevuelveLosTotales() throws Exception {
        LocalDate desde = LocalDate.of(2026, 11, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 30);
        when(service.resumir(USUARIO.id(), desde, hasta)).thenReturn(new ResumenResponse(
                desde, hasta, new BigDecimal("460.00"), new BigDecimal("3.50"), new BigDecimal("456.50"),
                List.of(new TotalCategoriaResponse(1L, "Comida", new BigDecimal("3.50")))));
        MockHttpServletRequest peticion = pedir("GET", "/resumen");
        peticion.addParameter("desde", "2026-11-01");
        peticion.addParameter("hasta", "2026-11-30");

        MockHttpServletResponse respuesta = ejecutar(servlet, peticion);

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("balance").decimalValue()).isEqualByComparingTo("456.50");
        assertThat(cuerpo(respuesta).get("gastosPorCategoria").get(0).get("nombre").asString()).isEqualTo("Comida");
    }

    @Test
    void resumenSinFechasDevuelve400() throws Exception {
        MockHttpServletRequest peticion = pedir("GET", "/resumen");
        peticion.addParameter("desde", "2026-11-01");

        MockHttpServletResponse respuesta = ejecutar(servlet, peticion);

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("Falta el parámetro 'hasta'");
        verifyNoInteractions(service);
    }

    @Test
    void crearDevuelve201ConLocation() throws Exception {
        when(service.crear(eq(USUARIO.id()), any(MovimientoRequest.class))).thenReturn(ALMUERZO);

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(pedir("POST", ""),
                "{\"monto\":3.50,\"fecha\":\"2026-11-17\",\"descripcion\":\"Almuerzo\",\"categoriaId\":1}"));

        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat(respuesta.getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/5");
        assertThat(cuerpo(respuesta).get("tipo").asString()).isEqualTo("GASTO");
    }

    @Test
    void crearRechazaMontoNegativoFechaFuturaYCategoriaVacia() throws Exception {
        String fechaFutura = LocalDate.now().plusDays(1).toString();

        MockHttpServletResponse respuesta = ejecutar(servlet,
                conJson(pedir("POST", ""), "{\"monto\":-5,\"fecha\":\"%s\"}".formatted(fechaFutura)));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        JsonNode campos = cuerpo(respuesta).get("campos");
        assertThat(campos.get("monto").asString()).isEqualTo("El monto debe ser mayor que cero");
        assertThat(campos.get("fecha").asString()).isEqualTo("La fecha no puede estar en el futuro");
        assertThat(campos.get("categoriaId").asString()).isEqualTo("La categoría es obligatoria");
        verifyNoInteractions(service);
    }

    @Test
    void actualizarConFechaMalEscritaDevuelve400() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet,
                conJson(pedir("PUT", "/5"), "{\"monto\":10,\"fecha\":\"17/11/2026\",\"categoriaId\":1}"));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        verifyNoInteractions(service);
    }

    @Test
    void eliminarDevuelve204() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("DELETE", "/5"));

        assertThat(respuesta.getStatus()).isEqualTo(204);
        verify(service).eliminar(USUARIO.id(), 5L);
    }

    @Test
    void elResumenSoloAceptaGet() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("DELETE", "/resumen"));

        assertThat(respuesta.getStatus()).isEqualTo(405);
        assertThat(respuesta.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET");
        verifyNoInteractions(service);
    }
}
