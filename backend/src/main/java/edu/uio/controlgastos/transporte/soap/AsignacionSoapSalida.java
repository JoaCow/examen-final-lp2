package edu.uio.controlgastos.transporte.soap;

import edu.uio.controlgastos.shared.soap.AdaptadorFecha;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlSchemaType;
import jakarta.xml.bind.annotation.XmlType;
import jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Una asignación en la respuesta SOAP: los mismos datos que {@link AsignacionResponse} en JSON.
 * Es una clase y no un record porque JAXB necesita un constructor vacío para armar el XML.
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "asignacion", propOrder = {"id", "codigo", "estudianteNombre", "representanteTelefono",
        "fechaInicio", "pension", "estado", "rutaId", "rutaNombre"})
public class AsignacionSoapSalida {

    private Long id;
    private String codigo;
    private String estudianteNombre;
    private String representanteTelefono;

    @XmlJavaTypeAdapter(AdaptadorFecha.class)
    @XmlSchemaType(name = "date")
    private LocalDate fechaInicio;

    private BigDecimal pension;
    private EstadoAsignacion estado;
    private Long rutaId;
    private String rutaNombre;

    static AsignacionSoapSalida de(AsignacionResponse asignacion) {
        AsignacionSoapSalida salida = new AsignacionSoapSalida();
        salida.id = asignacion.id();
        salida.codigo = asignacion.codigo();
        salida.estudianteNombre = asignacion.estudianteNombre();
        salida.representanteTelefono = asignacion.representanteTelefono();
        salida.fechaInicio = asignacion.fechaInicio();
        salida.pension = asignacion.pension();
        salida.estado = asignacion.estado();
        salida.rutaId = asignacion.rutaId();
        salida.rutaNombre = asignacion.rutaNombre();
        return salida;
    }
}
