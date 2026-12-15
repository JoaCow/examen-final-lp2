package edu.uio.controlgastos.transporte.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Modelo (la "M" de MVC): un recorrido del transporte y cuántos estudiantes caben. Se llama
 * RutaEscolar para no confundirla con {@code shared.servlet.Ruta}, que es la ruta de una URL.
 */
@Entity
@Table(name = "ruta")
public class RutaEscolar {

    public static final int LONGITUD_MAXIMA_NOMBRE = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = LONGITUD_MAXIMA_NOMBRE)
    private String nombre;

    @Column(nullable = false)
    private int capacidad;

    /** Constructor vacío que exige JPA. */
    protected RutaEscolar() {
    }

    public RutaEscolar(String nombre, int capacidad) {
        this.nombre = nombre;
        this.capacidad = capacidad;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public int getCapacidad() {
        return capacidad;
    }
}
