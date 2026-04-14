package co.edu.uniquindio.triage.config;

import co.edu.uniquindio.triage.domain.model.Usuario;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

@Slf4j
@Component
public class JwtUtils {

    @Value("${jwt.secret}")
    private String secretBase64;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        byte[] keyBytes = Base64.getDecoder().decode(secretBase64);
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generarToken(Usuario usuario) {
        Date ahora = new Date();
        Date exp = new Date(ahora.getTime() + this.expiration);
        return Jwts.builder()
                .subject(usuario.getId().toString())
                .claim("cedula", usuario.getCedula())
                .claim("nombre", usuario.getNombre())
                .claim("rol", usuario.getRol().name())
                .issuedAt(ahora)
                .expiration(exp)
                .signWith(secretKey)
                .compact();
    }

    public Long obtenerUsuarioId(String token) {
        return Long.parseLong(parseClaims(token).getSubject());
    }

    public String obtenerRol(String token) {
        return parseClaims(token).get("rol", String.class);
    }

    public long obtenerExpiracion() {
        return expiration;
    }

    public boolean validarToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.warn("Token expirado");
        } catch (JwtException e) {
            log.warn("Token inválido: {}", e.getMessage());
        }
        return false;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser().verifyWith(secretKey).build()
                .parseSignedClaims(token).getPayload();
    }
}
