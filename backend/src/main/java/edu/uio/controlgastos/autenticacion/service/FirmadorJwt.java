package edu.uio.controlgastos.autenticacion.service;

import edu.uio.controlgastos.autenticacion.model.Usuario;
import edu.uio.controlgastos.shared.exception.NoAutenticadoException;
import edu.uio.controlgastos.shared.seguridad.Rol;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Crea y comprueba los JWT (JSON Web Token). Un JWT son tres partes en Base64 separadas por puntos:
 * {@code cabecera.contenido.firma}. El contenido se puede leer (no va cifrado), pero no se puede
 * cambiar: la firma HMAC-SHA256 solo la puede calcular quien tiene el secreto, es decir, el servidor.
 */
@Component
public class FirmadorJwt {

    static final String TOKEN_INVALIDO = "El token no es válido. Vuelve a iniciar sesión";
    private static final Logger LOG = LoggerFactory.getLogger(FirmadorJwt.class);
    private static final String ALGORITMO = "HmacSHA256";
    private static final int BYTES_SECRETO = 32;
    private static final int PARTES = 3;
    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final String CABECERA = codificar("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final JsonMapper json;
    private final SecretKeySpec clave;

    /**
     * @param secreto viene de la variable de entorno JWT_SECRETO. Si falta, se genera uno al arrancar:
     *                todo funciona, pero al reiniciar el back hay que volver a iniciar sesión.
     */
    public FirmadorJwt(JsonMapper json, @Value("${app.jwt.secreto:}") String secreto) {
        this.json = json;
        this.clave = new SecretKeySpec(bytesDelSecreto(secreto), ALGORITMO);
    }

    /**
     * Lo que viaja dentro del token (los nombres cortos son los del estándar, RFC 7519).
     *
     * @param sub id del usuario (subject)
     * @param rol rol al iniciar sesión; es informativo: para autorizar se usa el de la base de datos
     * @param iat cuándo se creó, en segundos (issued at)
     * @param exp cuándo vence, en segundos (expiration)
     * @param jti identificador único: dos inicios de sesión en el mismo segundo dan tokens distintos
     */
    record Contenido(String sub, String usuario, Rol rol, long iat, long exp, String jti) {

        Long usuarioId() {
            return Long.valueOf(sub);
        }

        boolean vencioEn(Instant momento) {
            return momento.getEpochSecond() >= exp;
        }
    }

    String generar(Usuario usuario, Instant creadoEn, Instant expiraEn) {
        Contenido contenido = new Contenido(String.valueOf(usuario.getId()), usuario.getUsuario(), usuario.getRol(),
                creadoEn.getEpochSecond(), expiraEn.getEpochSecond(), Tokens.generar());
        String porFirmar = CABECERA + "." + codificar(json.writeValueAsBytes(contenido));
        return porFirmar + "." + firmar(porFirmar);
    }

    /**
     * Comprueba la firma y devuelve el contenido. Exige exactamente nuestra cabecera, así se rechaza
     * un token que diga usar otro algoritmo (por ejemplo, {@code "alg":"none"}).
     *
     * @throws NoAutenticadoException si el token está mal formado o fue modificado (401)
     */
    Contenido leer(String token) {
        String[] partes = token.split("\\.", -1);
        if (partes.length != PARTES || !CABECERA.equals(partes[0])) {
            throw new NoAutenticadoException(TOKEN_INVALIDO);
        }
        byte[] firmaEsperada = firmar(partes[0] + "." + partes[1]).getBytes(StandardCharsets.UTF_8);
        // isEqual tarda lo mismo acierte o no: no da pistas para adivinar la firma.
        if (!MessageDigest.isEqual(firmaEsperada, partes[2].getBytes(StandardCharsets.UTF_8))) {
            throw new NoAutenticadoException(TOKEN_INVALIDO);
        }
        return json.readValue(Base64.getUrlDecoder().decode(partes[1]), Contenido.class);
    }

    private String firmar(String texto) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(clave);
            return codificar(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar el token", e);
        }
    }

    private static String codificar(byte[] bytes) {
        return BASE64.encodeToString(bytes);
    }

    private static byte[] bytesDelSecreto(String secreto) {
        if (secreto.isBlank()) {
            LOG.warn("Falta JWT_SECRETO: se usa un secreto aleatorio y las sesiones se cerrarán al reiniciar");
            byte[] aleatorio = new byte[BYTES_SECRETO];
            new SecureRandom().nextBytes(aleatorio);
            return aleatorio;
        }
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < BYTES_SECRETO) {
            throw new IllegalStateException("JWT_SECRETO debe tener al menos %d caracteres".formatted(BYTES_SECRETO));
        }
        return bytes;
    }
}
