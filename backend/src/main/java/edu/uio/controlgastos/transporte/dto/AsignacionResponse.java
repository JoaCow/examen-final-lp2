package edu.uio.controlgastos.transporte.dto;

import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Vista (la "V" de MVC en una API JSON): una asignación con el nombre de su ruta, sin exponer la entidad. */
public record AsignacionResponse(
        Long id,
        String codigo,
        String estudianteNombre,
        String representanteTelefono,
        LocalDate fechaInicio,
        BigDecimal pension,
        EstadoAsignacion estado,
        Long rutaId,
        String rutaNombre
) {
}
