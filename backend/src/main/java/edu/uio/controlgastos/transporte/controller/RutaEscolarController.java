package edu.uio.controlgastos.transporte.controller;

import edu.uio.controlgastos.transporte.dto.RutaResponse;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controlador REST de las rutas: solo la lista, para llenar el select del formulario. */
@RestController
@RequestMapping(RutaEscolarController.RUTA)
public class RutaEscolarController {

    public static final String RUTA = "/api/v1/rutas";

    private final AsignacionService service;

    public RutaEscolarController(AsignacionService service) {
        this.service = service;
    }

    @GetMapping
    public List<RutaResponse> listar() {
        return service.listarRutas();
    }
}
