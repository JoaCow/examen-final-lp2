package edu.uio.controlgastos.autenticacion.service;

import edu.uio.controlgastos.autenticacion.dto.LoginRequest;
import edu.uio.controlgastos.autenticacion.dto.RegistroRequest;
import edu.uio.controlgastos.autenticacion.dto.SesionResponse;
import edu.uio.controlgastos.autenticacion.dto.UsuarioResponse;
import edu.uio.controlgastos.autenticacion.model.Sesion;
import edu.uio.controlgastos.autenticacion.model.Usuario;
import edu.uio.controlgastos.autenticacion.repository.SesionRepository;
import edu.uio.controlgastos.autenticacion.repository.UsuarioRepository;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.util.Textos;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de la autenticación:
 * <ul>
 *   <li>La cédula debe ser una cédula ecuatoriana válida ({@link CedulaEcuatoriana}) y no repetirse:
 *       una cuenta por persona.</li>
 *   <li>El nombre de usuario no se repite (se guarda en minúsculas).</li>
 *   <li>Al registrarse o entrar se crea una sesión con un JWT ({@link FirmadorJwt}) que dura
 *       {@code app.sesion.duracion-dias}.</li>
 *   <li>Si el usuario o la contraseña no coinciden, el mensaje no dice cuál de los dos falló.</li>
 *   <li>El primer usuario que se registra recibe los datos creados antes del login.</li>
 * </ul>
 */
@Service
@Transactional
public class AutenticacionServiceImpl implements AutenticacionService, ValidadorSesiones {

    static final String CREDENCIALES_INVALIDAS = "Usuario o contraseña incorrectos";
    static final String SESION_INVALIDA = "Tu sesión terminó. Vuelve a iniciar sesión";
    static final String CEDULA_INVALIDA = "Revisa la cédula";
    static final String CEDULA_REPETIDA = "Ya existe una cuenta con esa cédula";
    private static final String CAMPO_CEDULA = "cedula";

    private final UsuarioRepository usuarios;
    private final SesionRepository sesiones;
    private final CifradorContrasenas cifrador;
    private final FirmadorJwt jwt;
    private final List<DatosSinDueno> datosSinDueno;
    private final Clock reloj;
    private final Duration duracionSesion;

    public AutenticacionServiceImpl(
            UsuarioRepository usuarios,
            SesionRepository sesiones,
            CifradorContrasenas cifrador,
            FirmadorJwt jwt,
            List<DatosSinDueno> datosSinDueno,
            Clock reloj,
            @Value("${app.sesion.duracion-dias:7}") long diasSesion) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.cifrador = cifrador;
        this.jwt = jwt;
        this.datosSinDueno = datosSinDueno;
        this.reloj = reloj;
        this.duracionSesion = Duration.ofDays(diasSesion);
    }

    @Override
    public SesionResponse registrar(RegistroRequest request) {
        String cedula = validarCedula(request.cedula());
        String nombreUsuario = normalizarUsuario(request.usuario());
        if (usuarios.existsByUsuario(nombreUsuario)) {
            throw new ConflictoException("El usuario '%s' ya existe; elige otro".formatted(nombreUsuario));
        }
        if (usuarios.existsByCedula(cedula)) {
            throw new ConflictoException(CEDULA_REPETIDA);
        }
        boolean esElPrimero = usuarios.count() == 0;
        Usuario usuario = usuarios.save(new Usuario(
                nombreUsuario,
                Textos.limpiar(request.nombre()),
                cedula,
                cifrador.cifrar(request.contrasena()),
                Instant.now(reloj)));
        if (esElPrimero) {
            datosSinDueno.forEach(datos -> datos.asignarA(usuario.getId()));
        }
        return abrirSesion(usuario);
    }

    @Override
    public SesionResponse iniciarSesion(LoginRequest request) {
        Usuario usuario = usuarios.findByUsuario(normalizarUsuario(request.usuario()))
                .filter(encontrado -> cifrador.coincide(request.contrasena(), encontrado.getContrasenaHash()))
                .orElseThrow(() -> new NoAutenticadoException(CREDENCIALES_INVALIDAS));
        return abrirSesion(usuario);
    }

    @Override
    public void cerrarSesion(String token) {
        sesiones.deleteByTokenHash(Tokens.hash(token));
    }

    /**
     * Tres pasos: la firma del JWT es correcta, no venció y la sesión no se cerró. El rol sale de la
     * base de datos y no del token: si se lo quitan a alguien, deja de ser administrador al instante.
     * Si la sesión venció se borra; por eso no se deshace el borrado aunque se lance la excepción.
     */
    @Override
    @Transactional(noRollbackFor = NoAutenticadoException.class)
    public UsuarioAutenticado validar(String token) {
        FirmadorJwt.Contenido contenido = jwt.leer(token);
        if (contenido.vencioEn(Instant.now(reloj))) {
            sesiones.deleteByTokenHash(Tokens.hash(token));
            throw new NoAutenticadoException(SESION_INVALIDA);
        }
        if (!sesiones.existsByTokenHash(Tokens.hash(token))) {
            throw new NoAutenticadoException(SESION_INVALIDA);
        }
        Usuario usuario = usuarios.findById(contenido.usuarioId())
                .orElseThrow(() -> new NoAutenticadoException(SESION_INVALIDA));
        return new UsuarioAutenticado(usuario.getId(), usuario.getUsuario(), usuario.getNombre(), usuario.getRol());
    }

    private SesionResponse abrirSesion(Usuario usuario) {
        // El JWT guarda las fechas en segundos; se recortan para que el token y la base digan lo mismo.
        Instant ahora = Instant.now(reloj).truncatedTo(ChronoUnit.SECONDS);
        Instant expiraEn = ahora.plus(duracionSesion);
        String token = jwt.generar(usuario, ahora, expiraEn);
        sesiones.save(new Sesion(Tokens.hash(token), usuario.getId(), ahora, expiraEn));
        UsuarioResponse datosUsuario = new UsuarioResponse(
                usuario.getId(), usuario.getUsuario(), usuario.getNombre(), usuario.getRol());
        return new SesionResponse(token, expiraEn, datosUsuario);
    }

    /**
     * Devuelve la cédula sin espacios en los extremos, o responde 400 con el motivo en el campo
     * {@code cedula} (el mismo formato que los errores de @NotBlank, para que el front lo muestre igual).
     */
    private static String validarCedula(String cedula) {
        String limpia = Textos.limpiar(cedula);
        CedulaEcuatoriana.motivoInvalida(limpia).ifPresent(motivo -> {
            throw new DatosInvalidosException(CEDULA_INVALIDA, Map.of(CAMPO_CEDULA, motivo));
        });
        return limpia;
    }

    private static String normalizarUsuario(String usuario) {
        return Textos.limpiar(usuario).toLowerCase(Locale.ROOT);
    }
}
