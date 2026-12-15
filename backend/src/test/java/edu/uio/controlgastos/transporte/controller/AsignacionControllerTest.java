package edu.uio.controlgastos.transporte.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.ManejadorErroresRest;
import edu.uio.controlgastos.shared.seguridad.InterceptorSesion;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Pruebas del controlador REST: sesión, rol, validación y códigos HTTP. */
@ExtendWith(MockitoExtension.class)
class AsignacionControllerTest {

    private static final String RUTA = AsignacionController.RUTA;
    private static final String TOKEN = "Bearer token-de-prueba";
    private static final String DATOS_VALIDOS = """
            {"codigo":"ASG-0006","estudianteNombre":"Ana","representanteTelefono":"0991234567",
             "fechaInicio":"2027-01-04","pension":10,"estado":"ACTIVA","rutaId":2}""";

    @Mock
    private AsignacionService service;

    @Mock
    private ValidadorSesiones sesiones;

    private MockMvc api;

    @BeforeEach
    void configurar() {
        api = MockMvcBuilders.standaloneSetup(new AsignacionController(service))
                .addInterceptors(new InterceptorSesion(sesiones))
                .setControllerAdvice(new ManejadorErroresRest())
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT", "DELETE"})
    void sinTokenTodoDevuelve401(String metodo) throws Exception {
        api.perform(request(HttpMethod.valueOf(metodo), RUTA + "/1")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void elUsuarioComunNoPuedeEliminar() throws Exception {
        entrarComo(Rol.USUARIO);

        api.perform(delete(RUTA + "/1").header("Authorization", TOKEN)).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void elAdministradorElimina() throws Exception {
        entrarComo(Rol.ADMIN);

        api.perform(delete(RUTA + "/1").header("Authorization", TOKEN)).andExpect(status().isNoContent());
        verify(service).eliminar(1L);
    }

    @Test
    void crearDevuelve201ConLocation() throws Exception {
        entrarComo(Rol.USUARIO);
        when(service.crear(any())).thenReturn(new AsignacionResponse(6L, "ASG-0006", "Ana", "0991234567",
                LocalDate.of(2027, 1, 4), BigDecimal.TEN, EstadoAsignacion.ACTIVA, 2L, "Sur"));

        api.perform(crear(DATOS_VALIDOS))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", RUTA + "/6"));
    }

    @Test
    void unaRutaLlenaDa409ConElMensajeDelServicio() throws Exception {
        entrarComo(Rol.USUARIO);
        when(service.crear(any())).thenThrow(new ConflictoException("La ruta está llena"));

        api.perform(crear(DATOS_VALIDOS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La ruta está llena"));
    }

    @Test
    void losDatosInvalidosDan400ConUnMensajePorCampo() throws Exception {
        entrarComo(Rol.USUARIO);

        api.perform(crear("{\"codigo\":\"X-1\",\"estudianteNombre\":\" \",\"representanteTelefono\":\"099\",\"pension\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.length()").value(7));
        verifyNoInteractions(service);
    }

    @Test
    void unIdQueNoEsNumeroDa400() throws Exception {
        entrarComo(Rol.USUARIO);

        api.perform(get(RUTA + "/abc").header("Authorization", TOKEN)).andExpect(status().isBadRequest());
    }

    private static MockHttpServletRequestBuilder crear(String json) {
        return post(RUTA).header("Authorization", TOKEN).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private void entrarComo(Rol rol) {
        when(sesiones.validar("token-de-prueba")).thenReturn(new UsuarioAutenticado(10L, "ana", "Ana", rol));
    }
}
