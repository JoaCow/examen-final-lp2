package edu.uio.controlgastos.autenticacion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.autenticacion.dto.LoginRequest;
import edu.uio.controlgastos.autenticacion.dto.RegistroRequest;
import edu.uio.controlgastos.autenticacion.dto.SesionResponse;
import edu.uio.controlgastos.autenticacion.model.Sesion;
import edu.uio.controlgastos.autenticacion.model.Usuario;
import edu.uio.controlgastos.autenticacion.repository.SesionRepository;
import edu.uio.controlgastos.autenticacion.repository.UsuarioRepository;
import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import edu.uio.controlgastos.shared.seguridad.UsuarioAutenticado;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

/** Pruebas unitarias del registro, el inicio de sesión y la validación de tokens. */
@ExtendWith(MockitoExtension.class)
class AutenticacionServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-11-17T15:00:00Z");
    private static final long DIAS_SESION = 7;
    private static final Long ID_USUARIO = 10L;
    /** Cédula válida para las pruebas (no es de una persona real conocida; solo cumple el algoritmo). */
    private static final String CEDULA = "1710034065";

    private static final FirmadorJwt JWT =
            new FirmadorJwt(JsonMapper.shared(), "secreto-solo-para-pruebas-de-32-o-mas");

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private SesionRepository sesiones;

    @Mock
    private DatosSinDueno datosSinDueno;

    private final CifradorContrasenas cifrador = new CifradorPbkdf2(1_000);

    private AutenticacionServiceImpl service;

    @BeforeEach
    void configurar() {
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        service = new AutenticacionServiceImpl(
                usuarios, sesiones, cifrador, JWT, List.of(datosSinDueno), reloj, DIAS_SESION);
    }

    @Test
    void registrarGuardaElUsuarioEnMinusculasConLaContrasenaCifradaYAbreSesion() {
        when(usuarios.existsByUsuario("joaquin")).thenReturn(false);
        when(usuarios.count()).thenReturn(3L);
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> conId(invocacion.getArgument(0)));

        SesionResponse sesion = service.registrar(new RegistroRequest(" Joaquín ", "Joaquin", "clave-larga-1", CEDULA));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertThat(guardado.getValue().getUsuario()).isEqualTo("joaquin");
        assertThat(guardado.getValue().getNombre()).isEqualTo("Joaquín");
        assertThat(guardado.getValue().getContrasenaHash()).doesNotContain("clave-larga-1");
        assertThat(guardado.getValue().getRol()).isEqualTo(Rol.USUARIO);
        assertThat(JWT.leer(sesion.token()).usuarioId()).isEqualTo(ID_USUARIO);
        assertThat(sesion.expiraEn()).isEqualTo(AHORA.plus(Duration.ofDays(DIAS_SESION)));
        assertThat(sesion.usuario().usuario()).isEqualTo("joaquin");
        verify(datosSinDueno, never()).asignarA(anyLong());
    }

    @Test
    void elPrimerUsuarioRecibeLosDatosSinDueno() {
        when(usuarios.existsByUsuario("joaquin")).thenReturn(false);
        when(usuarios.count()).thenReturn(0L);
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> conId(invocacion.getArgument(0)));

        service.registrar(new RegistroRequest("Joaquín", "joaquin", "clave-larga-1", CEDULA));

        verify(datosSinDueno).asignarA(ID_USUARIO);
    }

    @Test
    void registrarRechazaUnUsuarioQueYaExiste() {
        when(usuarios.existsByUsuario("joaquin")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(new RegistroRequest("Otro", "JOAQUIN", "clave-larga-1", CEDULA)))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("joaquin");
        verify(usuarios, never()).save(any());
    }

    @Test
    void registrarGuardaLaCedulaSinEspacios() {
        when(usuarios.existsByUsuario("joaquin")).thenReturn(false);
        when(usuarios.existsByCedula(CEDULA)).thenReturn(false);
        when(usuarios.count()).thenReturn(3L);
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> conId(invocacion.getArgument(0)));

        service.registrar(new RegistroRequest("Joaquín", "joaquin", "clave-larga-1", " " + CEDULA + " "));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertThat(guardado.getValue().getCedula()).isEqualTo(CEDULA);
    }

    @Test
    void registrarConUnaCedulaInvalidaDevuelveElMotivoEnElCampoCedulaYNoGuarda() {
        assertThatThrownBy(() -> service.registrar(new RegistroRequest("Ana", "ana", "clave-larga-1", "1710034064")))
                .isInstanceOfSatisfying(DatosInvalidosException.class, error -> {
                    assertThat(error.getMessage()).isEqualTo(AutenticacionServiceImpl.CEDULA_INVALIDA);
                    assertThat(error.getCampos()).containsEntry("cedula", CedulaEcuatoriana.MENSAJE_VERIFICADOR);
                });
        verify(usuarios, never()).save(any());
    }

    @Test
    void registrarRechazaUnaCedulaQueYaTieneCuenta() {
        when(usuarios.existsByUsuario("ana")).thenReturn(false);
        when(usuarios.existsByCedula(CEDULA)).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(new RegistroRequest("Ana", "ana", "clave-larga-1", CEDULA)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage(AutenticacionServiceImpl.CEDULA_REPETIDA);
        verify(usuarios, never()).save(any());
    }

    @Test
    void iniciarSesionConLaContrasenaCorrectaGuardaSoloElHashDelToken() {
        Usuario usuario = conId(new Usuario("joaquin", "Joaquín", CEDULA, cifrador.cifrar("clave-larga-1"), AHORA));
        when(usuarios.findByUsuario("joaquin")).thenReturn(Optional.of(usuario));

        SesionResponse sesion = service.iniciarSesion(new LoginRequest("Joaquin", "clave-larga-1"));

        ArgumentCaptor<Sesion> guardada = ArgumentCaptor.forClass(Sesion.class);
        verify(sesiones).save(guardada.capture());
        assertThat(guardada.getValue().getTokenHash()).isEqualTo(Tokens.hash(sesion.token())).isNotEqualTo(sesion.token());
        assertThat(guardada.getValue().getUsuarioId()).isEqualTo(ID_USUARIO);
    }

    @Test
    void iniciarSesionConContrasenaIncorrectaOUsuarioInexistenteDaElMismoMensaje() {
        Usuario usuario = conId(new Usuario("joaquin", "Joaquín", CEDULA, cifrador.cifrar("clave-larga-1"), AHORA));
        when(usuarios.findByUsuario("joaquin")).thenReturn(Optional.of(usuario));
        when(usuarios.findByUsuario("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.iniciarSesion(new LoginRequest("joaquin", "otra-clave")))
                .isInstanceOf(NoAutenticadoException.class)
                .hasMessage(AutenticacionServiceImpl.CREDENCIALES_INVALIDAS);
        assertThatThrownBy(() -> service.iniciarSesion(new LoginRequest("nadie", "otra-clave")))
                .isInstanceOf(NoAutenticadoException.class)
                .hasMessage(AutenticacionServiceImpl.CREDENCIALES_INVALIDAS);
        verify(sesiones, never()).save(any());
    }

    @Test
    void validarDevuelveElUsuarioConElRolQueTieneEnLaBase() {
        Usuario usuario = conId(new Usuario("joaquin", "Joaquín", CEDULA, "hash", AHORA));
        String token = JWT.generar(usuario, AHORA, AHORA.plusSeconds(60));
        ReflectionTestUtils.setField(usuario, "rol", Rol.ADMIN); // Lo nombraron administrador después de entrar.
        when(sesiones.existsByTokenHash(Tokens.hash(token))).thenReturn(true);
        when(usuarios.findById(ID_USUARIO)).thenReturn(Optional.of(usuario));

        UsuarioAutenticado autenticado = service.validar(token);

        assertThat(autenticado).isEqualTo(new UsuarioAutenticado(ID_USUARIO, "joaquin", "Joaquín", Rol.ADMIN));
    }

    @Test
    void validarBorraUnaSesionVencidaYLaRechaza() {
        Usuario usuario = conId(new Usuario("joaquin", "Joaquín", CEDULA, "hash", AHORA));
        String token = JWT.generar(usuario, AHORA.minusSeconds(120), AHORA);

        assertThatThrownBy(() -> service.validar(token))
                .isInstanceOf(NoAutenticadoException.class)
                .hasMessage(AutenticacionServiceImpl.SESION_INVALIDA);
        verify(sesiones).deleteByTokenHash(Tokens.hash(token));
    }

    @Test
    void validarRechazaUnTokenBienFirmadoDeUnaSesionCerrada() {
        Usuario usuario = conId(new Usuario("joaquin", "Joaquín", CEDULA, "hash", AHORA));
        String token = JWT.generar(usuario, AHORA, AHORA.plusSeconds(60));
        when(sesiones.existsByTokenHash(Tokens.hash(token))).thenReturn(false);

        assertThatThrownBy(() -> service.validar(token)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void cerrarSesionBorraPorElHashDelToken() {
        service.cerrarSesion("token");

        verify(sesiones).deleteByTokenHash(Tokens.hash("token"));
    }

    private static Usuario conId(Usuario usuario) {
        ReflectionTestUtils.setField(usuario, "id", ID_USUARIO);
        return usuario;
    }
}
