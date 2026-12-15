package edu.uio.controlgastos.autenticacion.controller;

import edu.uio.controlgastos.autenticacion.dto.LoginRequest;
import edu.uio.controlgastos.autenticacion.dto.RegistroRequest;
import edu.uio.controlgastos.autenticacion.dto.UsuarioResponse;
import edu.uio.controlgastos.autenticacion.service.AutenticacionService;
import edu.uio.controlgastos.shared.exception.RutaNoEncontradaException;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.servlet.HerramientasServlet;
import edu.uio.controlgastos.shared.servlet.Ruta;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Controlador (la "C" de MVC) de la autenticación, hecho con un Servlet, en {@value #RUTA}:
 * <ul>
 *   <li>{@code POST /registro} (público) → 201 con el token</li>
 *   <li>{@code POST /login} (público) → 200 con el token</li>
 *   <li>{@code POST /logout} (con token) → 204</li>
 *   <li>{@code GET /yo} (con token) → 200 con los datos del usuario</li>
 * </ul>
 */
public class AutenticacionServlet extends ServletApi {

    public static final String RUTA = "/api/v1/auth";
    static final String REGISTRO = "registro";
    static final String LOGIN = "login";
    static final String LOGOUT = "logout";
    static final String YO = "yo";
    private static final String SOLO_POST = "POST";
    private static final String SOLO_GET = "GET";

    private final transient AutenticacionService service;

    public AutenticacionServlet(HerramientasServlet herramientas, AutenticacionService service) {
        super(herramientas);
        this.service = service;
    }

    @Override
    protected void doPost(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        Ruta ruta = ruta(peticion);
        if (ruta.es(REGISTRO)) {
            responder(respuesta, HttpServletResponse.SC_CREATED, service.registrar(leerJson(peticion, RegistroRequest.class)));
        } else if (ruta.es(LOGIN)) {
            responder(respuesta, HttpServletResponse.SC_OK, service.iniciarSesion(leerJson(peticion, LoginRequest.class)));
        } else if (ruta.es(LOGOUT)) {
            autenticar(peticion);
            service.cerrarSesion(token(peticion));
            responderSinContenido(respuesta);
        } else {
            throw metodoNoPermitido(peticion, ruta);
        }
    }

    @Override
    protected void doGet(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        Ruta ruta = ruta(peticion);
        if (!ruta.es(YO)) {
            throw metodoNoPermitido(peticion, ruta);
        }
        UsuarioAutenticado usuario = autenticar(peticion);
        responder(respuesta, HttpServletResponse.SC_OK,
                new UsuarioResponse(usuario.id(), usuario.usuario(), usuario.nombre(), usuario.rol()));
    }

    @Override
    protected String metodosPermitidos(Ruta ruta) {
        if (ruta.es(REGISTRO) || ruta.es(LOGIN) || ruta.es(LOGOUT)) {
            return SOLO_POST;
        }
        if (ruta.es(YO)) {
            return SOLO_GET;
        }
        // Cualquier otra ruta bajo /auth no existe.
        throw new RutaNoEncontradaException(ruta.completa());
    }
}
