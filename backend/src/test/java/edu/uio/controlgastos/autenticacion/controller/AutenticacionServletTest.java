package edu.uio.controlgastos.autenticacion.controller;

import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.TOKEN;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conJson;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.conToken;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.cuerpo;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.ejecutar;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.herramientas;
import static edu.uio.controlgastos.shared.servlet.ServletDePrueba.peticion;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.autenticacion.dto.LoginRequest;
import edu.uio.controlgastos.autenticacion.dto.RegistroRequest;
import edu.uio.controlgastos.autenticacion.dto.SesionResponse;
import edu.uio.controlgastos.autenticacion.dto.UsuarioResponse;
import edu.uio.controlgastos.autenticacion.service.AutenticacionService;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

/** Pruebas del servlet de autenticación: rutas públicas, validación y rutas protegidas. */
@ExtendWith(MockitoExtension.class)
class AutenticacionServletTest {

    private static final String RUTA = AutenticacionServlet.RUTA;
    private static final SesionResponse SESION = new SesionResponse(
            "token-nuevo", Instant.parse("2026-11-24T15:00:00Z"), new UsuarioResponse(10L, "ana", "Ana", Rol.USUARIO));

    @Mock
    private AutenticacionService service;

    @Mock
    private ValidadorSesiones validadorSesiones;

    private AutenticacionServlet servlet;

    @BeforeEach
    void configurar() {
        servlet = new AutenticacionServlet(herramientas(validadorSesiones), service);
    }

    @Test
    void registroEsPublicoYDevuelve201ConElTokenSinLaContrasena() throws Exception {
        when(service.registrar(any(RegistroRequest.class))).thenReturn(SESION);

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(peticion("POST", RUTA, "/registro"),
                "{\"nombre\":\"Ana\",\"usuario\":\"ana\",\"contrasena\":\"clave-larga-1\",\"cedula\":\"1710034065\"}"));

        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat(cuerpo(respuesta).get("token").asString()).isEqualTo("token-nuevo");
        assertThat(respuesta.getContentAsString()).doesNotContain("contrasena");
        verifyNoInteractions(validadorSesiones);
    }

    @Test
    void registroValidaUsuarioYContrasena() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(peticion("POST", RUTA, "/registro"),
                "{\"nombre\":\"Ana\",\"usuario\":\"a b\",\"contrasena\":\"corta\"}"));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(cuerpo(respuesta).get("campos").has("usuario")).isTrue();
        assertThat(cuerpo(respuesta).get("campos").get("contrasena").asString())
                .isEqualTo("La contraseña debe tener entre 8 y 100 caracteres");
        assertThat(cuerpo(respuesta).get("campos").get("cedula").asString()).isEqualTo("La cédula es obligatoria");
        verifyNoInteractions(service);
    }

    @Test
    void loginConCredencialesIncorrectasDevuelve401() throws Exception {
        when(service.iniciarSesion(any(LoginRequest.class)))
                .thenThrow(new NoAutenticadoException("Usuario o contraseña incorrectos"));

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(peticion("POST", RUTA, "/login"),
                "{\"usuario\":\"ana\",\"contrasena\":\"equivocada\"}"));

        assertThat(respuesta.getStatus()).isEqualTo(401);
        assertThat(cuerpo(respuesta).get("mensaje").asString()).isEqualTo("Usuario o contraseña incorrectos");
    }

    @Test
    void yoSinTokenDevuelve401YConTokenDevuelveElUsuario() throws Exception {
        when(validadorSesiones.validar(TOKEN)).thenReturn(new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO));

        MockHttpServletResponse sinToken = ejecutar(servlet, peticion("GET", RUTA, "/yo"));
        MockHttpServletResponse conSesion = ejecutar(servlet, conToken(peticion("GET", RUTA, "/yo")));

        assertThat(sinToken.getStatus()).isEqualTo(401);
        assertThat(conSesion.getStatus()).isEqualTo(200);
        assertThat(cuerpo(conSesion).get("usuario").asString()).isEqualTo("ana");
    }

    @Test
    void logoutCierraLaSesionDelToken() throws Exception {
        when(validadorSesiones.validar(TOKEN)).thenReturn(new UsuarioAutenticado(10L, "ana", "Ana", Rol.USUARIO));

        MockHttpServletResponse respuesta = ejecutar(servlet, conToken(peticion("POST", RUTA, "/logout")));

        assertThat(respuesta.getStatus()).isEqualTo(204);
        verify(service).cerrarSesion(TOKEN);
    }

    @Test
    void metodoEquivocadoEs405YRutaDesconocidaEs404() throws Exception {
        MockHttpServletResponse getLogin = ejecutar(servlet, peticion("GET", RUTA, "/login"));
        MockHttpServletResponse otraRuta = ejecutar(servlet, peticion("POST", RUTA, "/otra"));

        assertThat(getLogin.getStatus()).isEqualTo(405);
        assertThat(getLogin.getHeader(HttpHeaders.ALLOW)).isEqualTo("POST");
        assertThat(otraRuta.getStatus()).isEqualTo(404);
        verifyNoInteractions(service);
    }
}
