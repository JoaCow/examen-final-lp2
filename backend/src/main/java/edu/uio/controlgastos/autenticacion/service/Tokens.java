package edu.uio.controlgastos.autenticacion.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Genera los identificadores aleatorios de los JWT y calcula el hash con el que se guardan en la base. */
final class Tokens {

    /** 32 bytes aleatorios = 256 bits: imposible de adivinar. */
    private static final int BYTES_TOKEN = 32;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Tokens() {
    }

    /** Token aleatorio en Base64 apto para URL (43 caracteres). */
    static String generar() {
        byte[] bytes = new byte[BYTES_TOKEN];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 del token en hexadecimal. Basta un hash rápido porque el token ya es aleatorio. */
    static String hash(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no está disponible", e);
        }
    }
}
