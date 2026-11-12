package cfbd.co.sgt.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Verificación de correo sin estado (mejora 2026-11-12): el código no se
 * guarda en ningún lado. Se envía por correo y el cliente recibe un token
 * firmado que vence en REGISTRO_CODIGO_MINUTOS y contiene solo el email y un
 * HMAC del código; al registrarse devuelve token + código y aquí se recalcula
 * el HMAC.
 *
 * <p>Las claves se derivan de JWT_SECRET con etiquetas propias, así un token
 * de verificación nunca vale como token de acceso (JwtService usa otra clave)
 * y sin el secreto no se puede probar códigos fuera de línea. Los intentos en
 * línea los frena el rate limit de /api/auth/** (AUTH_RATE_LIMIT_PER_MINUTE).
 */
@Component
public class CodigoVerificacionService {

    private static final int DIGITOS = 6;

    private final SecretKey claveToken;
    private final SecretKeySpec claveCodigo;
    private final long vigenciaSegundos;
    private final SecureRandom random = new SecureRandom();

    /**
     * Para qué sirve el código: va firmado en el token, así uno emitido para
     * registrarse no vale para cambiar la contraseña y viceversa.
     */
    public enum Proposito {
        REGISTRO, CAMBIO_PASSWORD, RECUPERAR_PASSWORD
    }

    /** Código para el correo y token para el cliente. */
    public record Emision(String codigo, String token, long vigenciaSegundos) {
    }

    public CodigoVerificacionService(@Value("${app.jwt.secret}") String secreto,
                                     @Value("${app.registro.codigo-minutos:5}") long vigenciaMinutos) {
        byte[] base = secreto.getBytes(StandardCharsets.UTF_8);
        this.claveToken = Keys.hmacShaKeyFor(derivar(base, "sgt:registro:token"));
        this.claveCodigo = new SecretKeySpec(derivar(base, "sgt:registro:codigo"), "HmacSHA256");
        this.vigenciaSegundos = vigenciaMinutos * 60;
    }

    public Emision emitir(String email, Proposito proposito) {
        String codigo = String.format("%0" + DIGITOS + "d", random.nextInt((int) Math.pow(10, DIGITOS)));
        String nonce = UUID.randomUUID().toString();
        Instant ahora = Instant.now();
        String token = Jwts.builder()
                .subject(email)
                .id(nonce)
                .claim("proposito", proposito.name())
                .claim("h", huella(email, codigo, nonce))
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusSeconds(vigenciaSegundos)))
                .signWith(claveToken)
                .compact();
        return new Emision(codigo, token, vigenciaSegundos);
    }

    /** Devuelve el email verificado o lanza 400 si el token venció, fue alterado o el código no coincide. */
    public String verificar(String token, String codigo, Proposito proposito) {
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(claveToken).build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw invalido();
        }
        String email = claims.getSubject();
        String huella = claims.get("h", String.class);
        String codigoLimpio = codigo == null ? "" : codigo.replaceAll("\\s", "");
        if (!proposito.name().equals(claims.get("proposito", String.class)) || email == null || huella == null
                || claims.getId() == null) {
            throw invalido();
        }
        byte[] esperada = huella(email, codigoLimpio, claims.getId()).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(esperada, huella.getBytes(StandardCharsets.US_ASCII))) {
            throw invalido();
        }
        return email;
    }

    private String huella(String email, String codigo, String nonce) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(claveCodigo);
            byte[] valor = mac.doFinal((email + "\n" + codigo + "\n" + nonce).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(valor);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no disponible", e);
        }
    }

    private static byte[] derivar(byte[] secreto, String etiqueta) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto, "HmacSHA256"));
            return mac.doFinal(etiqueta.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no disponible", e);
        }
    }

    private static ResponseStatusException invalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El código es incorrecto o ya venció. Solicita uno nuevo.");
    }
}
