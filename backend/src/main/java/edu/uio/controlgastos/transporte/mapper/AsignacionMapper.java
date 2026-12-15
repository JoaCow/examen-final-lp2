package edu.uio.controlgastos.transporte.mapper;

import edu.uio.controlgastos.shared.util.Textos;
import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.dto.RutaResponse;
import edu.uio.controlgastos.transporte.model.Asignacion;
import edu.uio.controlgastos.transporte.model.RutaEscolar;
import org.springframework.stereotype.Component;

/** Convierte entre las entidades del módulo y sus DTO. No contiene reglas de negocio. */
@Component
public class AsignacionMapper {

    public Asignacion aEntidad(AsignacionRequest request, RutaEscolar ruta) {
        return new Asignacion(
                request.codigo(),
                Textos.limpiar(request.estudianteNombre()),
                request.representanteTelefono(),
                request.fechaInicio(),
                request.pension(),
                request.estado(),
                ruta);
    }

    public void actualizarEntidad(Asignacion asignacion, AsignacionRequest request, RutaEscolar ruta) {
        asignacion.actualizar(
                request.codigo(),
                Textos.limpiar(request.estudianteNombre()),
                request.representanteTelefono(),
                request.fechaInicio(),
                request.pension(),
                request.estado(),
                ruta);
    }

    public AsignacionResponse aRespuesta(Asignacion asignacion) {
        return new AsignacionResponse(
                asignacion.getId(),
                asignacion.getCodigo(),
                asignacion.getEstudianteNombre(),
                asignacion.getRepresentanteTelefono(),
                asignacion.getFechaInicio(),
                asignacion.getPension(),
                asignacion.getEstado(),
                asignacion.getRuta().getId(),
                asignacion.getRuta().getNombre());
    }

    public RutaResponse aRespuesta(RutaEscolar ruta) {
        return new RutaResponse(ruta.getId(), ruta.getNombre(), ruta.getCapacidad());
    }
}
