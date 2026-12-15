package edu.uio.controlgastos.autenticacion.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Modelo: una sesión abierta (por ejemplo, en el navegador o en el celular). El JWT ya dice quién
 * es y cuándo vence; esta fila existe para poder anularlo antes de tiempo al cerrar sesión.
 * Se guarda el hash SHA-256 del token, no el token: si alguien lee la base de datos,
 * no puede usar esos valores para entrar.
 */
@Entity
@Table(name = "sesiones")
public class Sesion {

    /** Largo de un SHA-256 escrito en hexadecimal. */
    public static final int LONGITUD_HASH_TOKEN = 64;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = LONGITUD_HASH_TOKEN)
    private String tokenHash;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    /** Constructor vacío que exige JPA. */
    protected Sesion() {
    }

    public Sesion(String tokenHash, Long usuarioId, Instant creadaEn, Instant expiraEn) {
        this.tokenHash = tokenHash;
        this.usuarioId = usuarioId;
        this.creadaEn = creadaEn;
        this.expiraEn = expiraEn;
    }

    public Long getId() {
        return id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }
}
