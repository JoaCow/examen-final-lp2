package edu.uio.controlgastos.autenticacion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.uio.controlgastos.autenticacion.model.Usuario;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

/** Pruebas del JWT: lo que se firma se puede leer y cualquier cambio lo invalida. */
class FirmadorJwtTest {

    private static final Instant AHORA = Instant.parse("2026-12-15T15:00:00Z");
    private static final Instant EXPIRA = AHORA.plusSeconds(60);
    private static final String SECRETO = "secreto-solo-para-pruebas-de-32-o-mas";

    private final FirmadorJwt jwt = new FirmadorJwt(JsonMapper.shared(), SECRETO);
    private final Usuario usuario = new Usuario("ana", "Ana", null, "hash", AHORA);

    @BeforeEach
    void ponerId() {
        ReflectionTestUtils.setField(usuario, "id", 10L);
    }

    @Test
    void leeLoQueFirmo() {
        FirmadorJwt.Contenido contenido = jwt.leer(jwt.generar(usuario, AHORA, EXPIRA));

        assertThat(contenido.usuarioId()).isEqualTo(10L);
        assertThat(contenido.rol()).isEqualTo(Rol.USUARIO);
        assertThat(contenido.vencioEn(EXPIRA.minusSeconds(1))).isFalse();
        assertThat(contenido.vencioEn(EXPIRA)).isTrue();
    }

    @Test
    void dosTokensDelMismoSegundoSonDistintos() {
        assertThat(jwt.generar(usuario, AHORA, EXPIRA)).isNotEqualTo(jwt.generar(usuario, AHORA, EXPIRA));
    }

    @Test
    void rechazaUnTokenAlQueLeCambiaronElRol() {
        String[] partes = jwt.generar(usuario, AHORA, EXPIRA).split("\\.");
        String contenido = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        String falso = partes[0] + "." + base64(contenido.replace("USUARIO", "ADMIN")) + "." + partes[2];

        assertThatThrownBy(() -> jwt.leer(falso)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void rechazaUnTokenSinFirmaConAlgoritmoNone() {
        String contenido = jwt.generar(usuario, AHORA, EXPIRA).split("\\.")[1];
        String sinFirma = base64("{\"alg\":\"none\",\"typ\":\"JWT\"}") + "." + contenido + ".";

        assertThatThrownBy(() -> jwt.leer(sinFirma)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void rechazaUnTokenFirmadoConOtroSecreto() {
        // Sin secreto configurado se genera uno aleatorio.
        String ajeno = new FirmadorJwt(JsonMapper.shared(), "").generar(usuario, AHORA, EXPIRA);

        assertThatThrownBy(() -> jwt.leer(ajeno)).isInstanceOf(NoAutenticadoException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "inventado", "a.b", "a.b.c", "..", "a.b.c.d"})
    void rechazaTextosQueNoSonUnJwt(String texto) {
        assertThatThrownBy(() -> jwt.leer(texto)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void noAceptaUnSecretoCorto() {
        assertThatThrownBy(() -> new FirmadorJwt(JsonMapper.shared(), "corto")).isInstanceOf(IllegalStateException.class);
    }

    private static String base64(String texto) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(texto.getBytes(StandardCharsets.UTF_8));
    }
}
