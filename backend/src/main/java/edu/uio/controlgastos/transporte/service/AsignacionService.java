package edu.uio.controlgastos.transporte.service;

import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.dto.RutaResponse;
import java.util.List;

/** Casos de uso del transporte escolar. Lo usan por igual el controlador REST y el servicio SOAP. */
public interface AsignacionService {

    List<AsignacionResponse> listar();

    AsignacionResponse obtener(Long id);

    AsignacionResponse obtenerPorCodigo(String codigo);

    AsignacionResponse crear(AsignacionRequest request);

    AsignacionResponse actualizar(Long id, AsignacionRequest request);

    void eliminar(Long id);

    /** Las rutas que se pueden elegir en el formulario. */
    List<RutaResponse> listarRutas();
}
