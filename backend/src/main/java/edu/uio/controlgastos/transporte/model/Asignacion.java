package edu.uio.controlgastos.transporte.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Modelo (la "M" de MVC): un estudiante asignado a una ruta del transporte escolar. */
@Entity
@Table(name = "asignacion")
public class Asignacion {

    public static final String PATRON_CODIGO = "^ASG-[0-9]{4}$";
    public static final int LONGITUD_CODIGO = 8;
    public static final int LONGITUD_MAXIMA_ESTUDIANTE = 100;
    public static final String PATRON_TELEFONO = "^[0-9]{10}$";
    public static final int LONGITUD_TELEFONO = 10;
    /** NUMERIC(10, 2): 8 enteros y 2 decimales. */
    public static final int DIGITOS_ENTEROS_PENSION = 8;
    public static final int DECIMALES_PENSION = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = LONGITUD_CODIGO)
    private String codigo;

    @Column(name = "estudiante_nombre", nullable = false, length = LONGITUD_MAXIMA_ESTUDIANTE)
    private String estudianteNombre;

    @Column(name = "representante_telefono", nullable = false, length = LONGITUD_TELEFONO)
    private String representanteTelefono;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false, precision = DIGITOS_ENTEROS_PENSION + DECIMALES_PENSION, scale = DECIMALES_PENSION)
    private BigDecimal pension;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoAsignacion estado;

    /** Muchas asignaciones pertenecen a una ruta (la FK ruta_id). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ruta_id", nullable = false)
    private RutaEscolar ruta;

    /** Constructor vacío que exige JPA. */
    protected Asignacion() {
    }

    public Asignacion(String codigo, String estudianteNombre, String representanteTelefono, LocalDate fechaInicio,
                      BigDecimal pension, EstadoAsignacion estado, RutaEscolar ruta) {
        actualizar(codigo, estudianteNombre, representanteTelefono, fechaInicio, pension, estado, ruta);
    }

    /** Reemplaza todos los datos editables (un PUT envía el recurso completo). */
    public final void actualizar(String codigo, String estudianteNombre, String representanteTelefono,
                                 LocalDate fechaInicio, BigDecimal pension, EstadoAsignacion estado, RutaEscolar ruta) {
        this.codigo = codigo;
        this.estudianteNombre = estudianteNombre;
        this.representanteTelefono = representanteTelefono;
        this.fechaInicio = fechaInicio;
        this.pension = pension;
        this.estado = estado;
        this.ruta = ruta;
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getEstudianteNombre() {
        return estudianteNombre;
    }

    public String getRepresentanteTelefono() {
        return representanteTelefono;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public BigDecimal getPension() {
        return pension;
    }

    public EstadoAsignacion getEstado() {
        return estado;
    }

    public RutaEscolar getRuta() {
        return ruta;
    }
}
