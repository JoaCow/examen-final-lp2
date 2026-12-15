package edu.uio.controlgastos.transporte.controller;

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

import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/** Pruebas del servlet de asignaciones: sesión, rol, validación y códigos HTTP. */
@ExtendWith(MockitoExtension.class)
class AsignacionServletTest {

    private static final String RUTA = AsignacionServlet.RUTA;

    @Mock
    private AsignacionService service;

    @Mock
    private ValidadorSesiones sesiones;

    private AsignacionServlet servlet;

    @BeforeEach
    void configurar() {
        servlet = new AsignacionServlet(herramientas(sesiones), service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "DELETE"})
    void sinTokenTodoDevuelve401(String metodo) throws Exception {
        assertThat(ejecutar(servlet, peticion(metodo, RUTA, "/1")).getStatus()).isEqualTo(401);
        verifyNoInteractions(service);
    }

    @Test
    void elUsuarioComunNoPuedeEliminar() throws Exception {
        entrarComo(Rol.USUARIO);

        assertThat(ejecutar(servlet, conToken(peticion("DELETE", RUTA, "/1"))).getStatus()).isEqualTo(403);
        verifyNoInteractions(service);
    }

    @Test
    void elAdministradorElimina() throws Exception {
        entrarComo(Rol.ADMIN);

        assertThat(ejecutar(servlet, conToken(peticion("DELETE", RUTA, "/1"))).getStatus()).isEqualTo(204);
        verify(service).eliminar(1L);
    }

    @Test
    void crearDevuelve201ConLocation() throws Exception {
        entrarComo(Rol.USUARIO);
        when(service.crear(any())).thenReturn(new AsignacionResponse(6L, "ASG-0006", "Ana", "0991234567",
                LocalDate.of(2027, 1, 4), BigDecimal.TEN, EstadoAsignacion.ACTIVA, 2L, "Sur"));

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(conToken(peticion("POST", RUTA, "")), """
                {"codigo":"ASG-0006","estudianteNombre":"Ana","representanteTelefono":"0991234567",
                 "fechaInicio":"2027-01-04","pension":10,"estado":"ACTIVA","rutaId":2}"""));

        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat(respuesta.getHeader("Location")).isEqualTo(RUTA + "/6");
    }

    @Test
    void losDatosInvalidosDan400ConUnMensajePorCampo() throws Exception {
        entrarComo(Rol.USUARIO);

        MockHttpServletResponse respuesta = ejecutar(servlet, conJson(conToken(peticion("POST", RUTA, "")), """
                {"codigo":"X-1","estudianteNombre":" ","representanteTelefono":"099","pension":0}"""));

        assertThat(respuesta.getStatus()).isEqualTo(400);
        JsonNode campos = cuerpo(respuesta).get("campos");
        assertThat(campos.propertyNames()).containsExactlyInAnyOrder("codigo", "estudianteNombre",
                "representanteTelefono", "fechaInicio", "pension", "estado", "rutaId");
        verifyNoInteractions(service);
    }

    private void entrarComo(Rol rol) {
        when(sesiones.validar(TOKEN)).thenReturn(new UsuarioAutenticado(10L, "ana", "Ana", rol));
    }
}
