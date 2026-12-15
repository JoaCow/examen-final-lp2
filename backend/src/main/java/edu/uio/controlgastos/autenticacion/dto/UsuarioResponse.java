package edu.uio.controlgastos.autenticacion.dto;

import edu.uio.controlgastos.shared.seguridad.Rol;

/** Datos públicos de un usuario (nunca incluye la contraseña). */
public record UsuarioResponse(Long id, String usuario, String nombre, Rol rol) {
}
