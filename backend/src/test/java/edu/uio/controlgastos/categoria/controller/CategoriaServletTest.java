package edu.uio.controlgastos.categoria.controller;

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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.categoria.dto.CategoriaRequest;
import edu.uio.controlgastos.categoria.dto.CategoriaResponse;
import edu.uio.controlgastos.categoria.model.TipoMovimiento;
import edu.uio.controlgastos.categoria.service.CategoriaService;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.RecursoNoEncontradoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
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

/** Pruebas del servlet de categorías: rutas, métodos, códigos HTTP, validación, errores y sesión. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CategoriaServletTest {

    private static final String RUTA = CategoriaServlet.RUTA;
    private static final UsuarioAutenticado USUARIO = new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO);

    @Mock
    private CategoriaService service;

    @Mock
    private ValidadorSesiones validadorSesiones;

    private CategoriaServlet servlet;

    @BeforeEach
    void configurar() {
        servlet = new CategoriaServlet(herramientas(validadorSesiones), service);
        when(validadorSesiones.validar(TOKEN)).thenReturn(USUARIO);
    }

    private static MockHttpServletRequest pedir(String metodo, String resto) {
        return conToken(peticion(metodo, RUTA, resto));
    }

    @Test
    void sinTokenDevuelve401YNoLlegaAlServicio() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, peticion("GET", RUTA, ""));

        assertThat(respuesta.getStatus()).isEqualTo(401);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("Inicia sesión para continuar");
        verifyNoInteractions(service);
    }

    @Test
    void listarDevuelveLasCategoriasDelUsuarioConElTotal() throws Exception {
        when(service.listar(USUARIO.id())).thenReturn(List.of(
                new CategoriaResponse(1L, "Comida", TipoMovimiento.GASTO, null),
                new CategoriaResponse(2L, "Sueldo", TipoMovimiento.INGRESO, null)));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", ""));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentType()).startsWith("application/json");
        assertThat(respuesta.getHeader(CategoriaServlet.CABECERA_TOTAL)).isEqualTo("2");
        assertThat(cuerpo(respuesta).get(1).get("tipo").asString()).isEqualTo("INGRESO");
    }

    @Test
    void obtenerUnaCategoriaInexistenteDevuelve404() throws Exception {
        when(service.obtener(USUARIO.id(), 99L)).thenThrow(new RecursoNoEncontradoException("la categoría", 99L));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", "/99"));

        assertThat(respuesta.getStatus()).isEqualTo(404);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("No existe la categoría con id 99");
    }

    @Test
    void obtenerConUnIdQueNoEsNumeroDevuelve400() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", "/abc"));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("El valor 'abc' no es válido para 'id'");
    }

    @Test
    void crearDevuelve201ConLocationEIgnoraUnIdEnviadoPorElCliente() throws Exception {
        CategoriaRequest esperado = new CategoriaRequest("Comida", TipoMovimiento.GASTO, null);
        when(service.crear(USUARIO.id(), esperado)).thenReturn(new CategoriaResponse(7L, "Comida", TipoMovimiento.GASTO, null));

        MockHttpServletResponse respuesta = ejecutar(servlet,
                conJson(pedir("POST", ""), "{\"id\":999,\"nombre\":\"Comida\",\"tipo\":\"GASTO\"}"));

        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat(respuesta.getHeader(HttpHeaders.LOCATION)).isEqualTo(RUTA + "/7");
        assertThat(cuerpo(respuesta).get("id").asLong()).isEqualTo(7L);
        verify(service).crear(USUARIO.id(), esperado);
    }

    @Test
    void crearConDatosInvalidosDevuelve400ConLosCampos() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(pedir("POST", ""), "{\"nombre\":\"   \"}"));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        JsonNode error = cuerpo(respuesta);
        assertThat(error.get("mensaje").asString()).isEqualTo("Hay datos inválidos en la petición");
        assertThat(error.get("campos").get("nombre").asString()).isEqualTo("El nombre es obligatorio");
        assertThat(error.get("campos").has("tipo")).isTrue();
        verifyNoInteractions(service);
    }

    @Test
    void crearSinJsonDevuelve415() throws Exception {
        MockHttpServletRequest peticion = pedir("POST", "");
        peticion.setContentType("text/plain");
        peticion.setContent("Comida".getBytes());

        assertThat(ejecutar(servlet, peticion).getStatus()).isEqualTo(415);
        verifyNoInteractions(service);
    }

    @Test
    void crearConJsonMalFormadoOUnTipoQueNoExisteDevuelve400() throws Exception {
        assertThat(ejecutar(servlet, conJson(pedir("POST", ""), "{\"nombre\":")).getStatus()).isEqualTo(400);
        assertThat(ejecutar(servlet, conJson(pedir("POST", ""), "{\"nombre\":\"Comida\",\"tipo\":\"AHORRO\"}")).getStatus())
                .isEqualTo(400);
        verifyNoInteractions(service);
    }

    @Test
    void actualizarDevuelve200() throws Exception {
        when(service.actualizar(eq(USUARIO.id()), eq(3L), any(CategoriaRequest.class)))
                .thenReturn(new CategoriaResponse(3L, "Alimentación", TipoMovimiento.GASTO, null));

        MockHttpServletResponse respuesta = ejecutar(servlet,
                conJson(pedir("PUT", "/3"), "{\"nombre\":\"Alimentación\",\"tipo\":\"GASTO\"}"));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("nombre").asString()).isEqualTo("Alimentación");
    }

    @Test
    void eliminarDevuelve204YUnaCategoriaEnUsoDevuelve409() throws Exception {
        doThrow(new ConflictoException("No se puede eliminar 'Comida'")).when(service).eliminar(USUARIO.id(), 1L);

        MockHttpServletResponse eliminada = ejecutar(servlet, pedir("DELETE", "/2"));
        MockHttpServletResponse enUso = ejecutar(servlet, pedir("DELETE", "/1"));

        assertThat(eliminada.getStatus()).isEqualTo(204);
        assertThat(eliminada.getContentAsByteArray()).isEmpty();
        verify(service).eliminar(USUARIO.id(), 2L);
        assertThat(enUso.getStatus()).isEqualTo(409);
    }

    @Test
    void unMetodoQueLaRutaNoAceptaDevuelve405ConLaCabeceraAllow() throws Exception {
        MockHttpServletResponse putColeccion = ejecutar(servlet, conJson(pedir("PUT", ""), "{}"));
        MockHttpServletResponse postElemento = ejecutar(servlet, conJson(pedir("POST", "/5"), "{}"));

        assertThat(putColeccion.getStatus()).isEqualTo(405);
        assertThat(putColeccion.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET, POST");
        assertThat(postElemento.getStatus()).isEqualTo(405);
        assertThat(postElemento.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET, PUT, DELETE");
        verifyNoInteractions(service);
    }

    @Test
    void unErrorInesperadoDevuelve500SinMostrarDetalles() throws Exception {
        when(service.listar(USUARIO.id())).thenThrow(new IllegalStateException("detalle interno de la base"));

        MockHttpServletResponse respuesta = ejecutar(servlet, pedir("GET", ""));

        assertThat(respuesta.getStatus()).isEqualTo(500);
        assertThat(respuesta.getContentAsString()).doesNotContain("detalle interno");
    }
}
