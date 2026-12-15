package edu.uio.controlgastos.shared.seguridad;

import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Se ejecuta antes de los {@code @RestController} del módulo de transporte (ver {@code TransporteConfig}):
 * <ol>
 *   <li><b>Autenticación:</b> exige un JWT válido en {@code Authorization: Bearer}; si no, 401.</li>
 *   <li><b>Autorización:</b> eliminar (DELETE) exige el rol ADMIN; si no, 403.</li>
 * </ol>
 * Al estar en un solo lugar, ningún endpoint del módulo puede quedar sin proteger por olvido.
 */
@Component
public class InterceptorSesion implements HandlerInterceptor {

    private final ValidadorSesiones sesiones;

    public InterceptorSesion(ValidadorSesiones sesiones) {
        this.sesiones = sesiones;
    }

    @Override
    public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object controlador) {
        String token = TokenBearer.extraer(peticion.getHeader(HttpHeaders.AUTHORIZATION))
                .orElseThrow(() -> new NoAutenticadoException(ServletApi.MENSAJE_SIN_SESION));
        UsuarioAutenticado usuario = sesiones.validar(token);
        if (HttpMethod.DELETE.matches(peticion.getMethod())) {
            usuario.exigirAdministrador();
        }
        return true;
    }
}
