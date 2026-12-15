package edu.uio.controlgastos.transporte.controller;

import edu.uio.controlgastos.shared.servlet.HerramientasServlet;
import edu.uio.controlgastos.shared.servlet.Ruta;
import edu.uio.controlgastos.shared.servlet.ServletApi;
import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Controlador (la "C" de MVC) de las asignaciones, en {@value #RUTA}. Todas las rutas exigen sesión (401):
 * <ul>
 *   <li>{@code GET /} → 200 con la lista</li>
 *   <li>{@code GET /{id}} → 200 con una asignación</li>
 *   <li>{@code POST /} → 201 con la asignación creada y la cabecera Location</li>
 *   <li>{@code PUT /{id}} → 200 con la asignación editada</li>
 *   <li>{@code DELETE /{id}} → 204, solo para el administrador (403 para el otro rol)</li>
 * </ul>
 * Las reglas de negocio están en {@link AsignacionService}; aquí solo se traduce HTTP.
 */
public class AsignacionServlet extends ServletApi {

    public static final String RUTA = "/api/v1/asignaciones";
    private static final String METODOS_COLECCION = "GET, POST";
    private static final String METODOS_ELEMENTO = "GET, PUT, DELETE";

    private final transient AsignacionService service;

    public AsignacionServlet(HerramientasServlet herramientas, AsignacionService service) {
        super(herramientas);
        this.service = service;
    }

    @Override
    protected void doGet(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        autenticar(peticion);
        Ruta ruta = ruta(peticion);
        responder(respuesta, HttpServletResponse.SC_OK, ruta.esRaiz() ? service.listar() : service.obtener(ruta.id()));
    }

    @Override
    protected void doPost(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        autenticar(peticion);
        Ruta ruta = ruta(peticion);
        if (!ruta.esRaiz()) {
            throw metodoNoPermitido(peticion, ruta);
        }
        AsignacionResponse creada = service.crear(leerJson(peticion, AsignacionRequest.class));
        responderCreado(respuesta, RUTA + "/" + creada.id(), creada);
    }

    @Override
    protected void doPut(HttpServletRequest peticion, HttpServletResponse respuesta) throws IOException {
        autenticar(peticion);
        Ruta ruta = ruta(peticion);
        if (ruta.esRaiz()) {
            throw metodoNoPermitido(peticion, ruta);
        }
        Long id = ruta.id();
        responder(respuesta, HttpServletResponse.SC_OK,
                service.actualizar(id, leerJson(peticion, AsignacionRequest.class)));
    }

    @Override
    protected void doDelete(HttpServletRequest peticion, HttpServletResponse respuesta) {
        autenticar(peticion).exigirAdministrador();
        Ruta ruta = ruta(peticion);
        if (ruta.esRaiz()) {
            throw metodoNoPermitido(peticion, ruta);
        }
        service.eliminar(ruta.id());
        responderSinContenido(respuesta);
    }

    @Override
    protected String metodosPermitidos(Ruta ruta) {
        return ruta.esRaiz() ? METODOS_COLECCION : METODOS_ELEMENTO;
    }
}
