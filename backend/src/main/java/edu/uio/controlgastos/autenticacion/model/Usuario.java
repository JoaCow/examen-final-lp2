package edu.uio.controlgastos.autenticacion.model;

import edu.uio.controlgastos.shared.seguridad.Rol;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Modelo: una persona que usa la app. La contraseña nunca se guarda tal cual,
 * solo su versión cifrada (ver {@code CifradorContrasenas}).
 */
@Entity
@Table(name = "usuarios")
public class Usuario {

    public static final int LONGITUD_MINIMA_USUARIO = 3;
    public static final int LONGITUD_MAXIMA_USUARIO = 30;
    public static final int LONGITUD_MAXIMA_NOMBRE = 60;
    public static final int LONGITUD_CEDULA = 10;
    /** Letras sin tilde, números, punto, guion y guion bajo. */
    public static final String PATRON_USUARIO = "^[A-Za-z0-9._-]+$";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Siempre en minúsculas, para que "Joaquin" y "joaquin" sean el mismo usuario. */
    @Column(nullable = false, unique = true, length = LONGITUD_MAXIMA_USUARIO)
    private String usuario;

    @Column(nullable = false, length = LONGITUD_MAXIMA_NOMBRE)
    private String nombre;

    /**
     * Cédula ecuatoriana (10 dígitos), única: una cuenta por persona. Puede ser null solo en las
     * cuentas creadas antes de pedirla (2026-12-02); PostgreSQL permite varios null en una columna única.
     */
    @Column(unique = true, length = LONGITUD_CEDULA)
    private String cedula;

    @Column(name = "contrasena_hash", nullable = false)
    private String contrasenaHash;

    /** Toda cuenta nueva es USUARIO: el registro es público y nadie puede nombrarse administrador. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Rol rol = Rol.USUARIO;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    /** Constructor vacío que exige JPA. */
    protected Usuario() {
    }

    public Usuario(String usuario, String nombre, String cedula, String contrasenaHash, Instant creadoEn) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.cedula = cedula;
        this.contrasenaHash = contrasenaHash;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public String getUsuario() {
        return usuario;
    }

    public String getNombre() {
        return nombre;
    }

    public String getCedula() {
        return cedula;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public Rol getRol() {
        return rol;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
