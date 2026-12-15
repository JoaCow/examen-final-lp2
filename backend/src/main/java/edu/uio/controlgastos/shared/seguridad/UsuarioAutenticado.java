package edu.uio.controlgastos.shared.seguridad;

import edu.uio.controlgastos.shared.exception.AccesoDenegadoException;

/**
 * El usuario dueño de la petición actual. Lo obtiene cada servlet a partir del token
 * y lo usa para trabajar solo con los datos de ese usuario.
 *
 * @param id      id del usuario (se usa para filtrar categorías y movimientos)
 * @param usuario nombre de usuario con el que inicia sesión
 * @param nombre  nombre para mostrar
 * @param rol     qué acciones puede hacer
 */
public record UsuarioAutenticado(Long id, String usuario, String nombre, Rol rol) {

    /**
     * Autorización: se llama después de autenticar, en las acciones reservadas al administrador.
     *
     * @throws AccesoDenegadoException si el usuario no es administrador (403)
     */
    public void exigirAdministrador() {
        if (rol != Rol.ADMIN) {
            throw new AccesoDenegadoException("Solo un administrador puede hacer esta acción");
        }
    }
}
