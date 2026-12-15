package edu.uio.controlgastos.transporte.controller;

import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST (la "C" de MVC) de las asignaciones. Solo traduce HTTP: las reglas de negocio están
 * en {@link AsignacionService}, la sesión y el rol los revisa antes {@code InterceptorSesion} (401 y 403),
 * y los errores los convierte en JSON {@code ManejadorErroresRest}.
 */
@RestController
@RequestMapping(AsignacionController.RUTA)
public class AsignacionController {

    public static final String RUTA = "/api/v1/asignaciones";

    private final AsignacionService service;

    public AsignacionController(AsignacionService service) {
        this.service = service;
    }

    @GetMapping
    public List<AsignacionResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public AsignacionResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    /** 201 Created, con la cabecera Location que indica dónde quedó el recurso nuevo. */
    @PostMapping
    public ResponseEntity<AsignacionResponse> crear(@Valid @RequestBody AsignacionRequest request) {
        AsignacionResponse creada = service.crear(request);
        return ResponseEntity.created(URI.create(RUTA + "/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    public AsignacionResponse actualizar(@PathVariable Long id, @Valid @RequestBody AsignacionRequest request) {
        return service.actualizar(id, request);
    }

    /** 204 No Content. Solo llega aquí un administrador. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
