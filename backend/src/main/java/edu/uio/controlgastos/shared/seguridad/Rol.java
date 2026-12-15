package edu.uio.controlgastos.shared.seguridad;

/** Rol de una cuenta. Al registrarse siempre se recibe USUARIO; ADMIN solo se asigna desde la base de datos. */
public enum Rol {
    ADMIN,
    USUARIO
}
