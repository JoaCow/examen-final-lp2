package edu.uio.controlgastos.transporte.dto;

import edu.uio.controlgastos.transporte.model.Asignacion;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos que el cliente envía para crear o editar una asignación. Ejemplo:
 * {"codigo":"ASG-0006","estudianteNombre":"Ana Ruiz","representanteTelefono":"0991234567",
 * "fechaInicio":"2027-01-04","pension":45.50,"estado":"ACTIVA","rutaId":2}
 */
public record AsignacionRequest(
        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = Asignacion.PATRON_CODIGO, message = "El código debe tener el formato ASG-0001")
        String codigo,

        @NotBlank(message = "El nombre del estudiante es obligatorio")
        @Size(max = Asignacion.LONGITUD_MAXIMA_ESTUDIANTE,
                message = "El nombre del estudiante no puede tener más de {max} caracteres")
        String estudianteNombre,

        @NotBlank(message = "El teléfono del representante es obligatorio")
        @Pattern(regexp = Asignacion.PATRON_TELEFONO, message = "El teléfono debe tener 10 dígitos")
        String representanteTelefono,

        @NotNull(message = "La fecha de inicio es obligatoria (formato AAAA-MM-DD)")
        LocalDate fechaInicio,

        @NotNull(message = "La pensión es obligatoria")
        @Positive(message = "La pensión debe ser mayor que cero")
        @Digits(integer = Asignacion.DIGITOS_ENTEROS_PENSION, fraction = Asignacion.DECIMALES_PENSION,
                message = "La pensión admite hasta {integer} dígitos enteros y {fraction} decimales")
        BigDecimal pension,

        @NotNull(message = "El estado es obligatorio (ACTIVA o SUSPENDIDA)")
        EstadoAsignacion estado,

        @NotNull(message = "La ruta es obligatoria")
        Long rutaId
) {
}
