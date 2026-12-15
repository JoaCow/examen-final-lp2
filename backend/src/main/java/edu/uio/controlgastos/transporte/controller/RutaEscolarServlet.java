package edu.uio.controlgastos.transporte.controller;

import edu.uio.controlgastos.shared.exception.RutaNoEncontradaException;
import edu.uio.controlgastos.shared.servlet.HerramientasServlet;
import edu.uio.controlgastos.shared.servlet.Ruta;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Controlador de las rutas, en {@value #RUTA}: solo {@code GET /}, para llenar el select del formulario. */
public class RutaEscolarServlet extends ServletApi {

    public static final String RUTA = "/api/v1/rutas";
    private static final String SOLO_GET = "GET";

    private final transient AsignacionService service;

    public RutaEscolarServlet(HerramientasServlet herramientas, AsignacionService service) {
        super(herramientas);
        this.service = service;
    }

    @Override
    protected void doGet(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        autenticar(peticion);
        Ruta ruta = ruta(peticion);
        if (!ruta.esRaiz()) {
            throw new RutaNoEncontradaException(ruta.completa());
        }
        responder(respuesta, HttpServletResponse.SC_OK, service.listarRutas());
    }

    @Override
    protected String metodosPermitidos(Ruta ruta) {
        return SOLO_GET;
    }
}
