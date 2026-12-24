package com.soa.auth.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    @Value("${app.jwt.expiration-ms:900000}")
    private long jwtExpirationMs = 900_000L;

    @Value("${app.jwt.private-key-pem:}")
    private String privateKeyPem;

    @Value("${app.jwt.public-key-pem:}")
    private String publicKeyPem;

    @Value("${app.jwt.key-id:qnu-nckh-rs256-v1}")
    private String keyId = "qnu-nckh-rs256-v1";

    private JWKSet jwkSet;
    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;

    @PostConstruct
    public void initKeys() {
        try {
            RSAPublicKey publicKey;
            RSAPrivateKey privateKey;
            if (privateKeyPem != null && !privateKeyPem.isBlank()
                    && publicKeyPem != null && !publicKeyPem.isBlank()) {
                privateKey = RsaKeyConverters.pkcs8().convert(new ByteArrayInputStream(privateKeyPem.getBytes(StandardCharsets.UTF_8)));
                publicKey = RsaKeyConverters.x509().convert(new ByteArrayInputStream(publicKeyPem.getBytes(StandardCharsets.UTF_8)));
                log.info("Đã nạp cặp khóa RSA-2048 từ cấu hình môi trường (kid={})", keyId);
            } else {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                KeyPair kp = gen.generateKeyPair();
                privateKey = (RSAPrivateKey) kp.getPrivate();
                publicKey = (RSAPublicKey) kp.getPublic();
                log.info("Đã khởi tạo cặp khóa RSA-2048 động (kid={}); công bố khóa công khai tại /.well-known/jwks.json", keyId);
            }
            RSAKey rsaKey = new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyUse(KeyUse.SIGNATURE)
                    .keyID(keyId)
                    .build();
            this.jwkSet = new JWKSet(rsaKey);
            this.jwtEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(jwkSet));
            this.jwtDecoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể khởi tạo cặp khóa RSA-2048 cho JWT RS256", e);
        }
    }

    public String generateToken(String username, String role, String fullName, String identifier, String maKhoa) {
        return generateToken(username, role, fullName, identifier, maKhoa, false, null);
    }

    public String generateToken(String username, String role, String fullName, String identifier, String maKhoa, boolean mustChangePassword) {
        return generateToken(username, role, fullName, identifier, maKhoa, mustChangePassword, null);
    }

    public String generateToken(String username, String role, String fullName, String identifier, String maKhoa, boolean mustChangePassword, String sessionId) {
        if (jwtEncoder == null) initKeys();
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer("qnu-nckh-auth")
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plusMillis(jwtExpirationMs))
                .claim("role", role)
                .claim("name", fullName != null ? fullName : "")
                .claim("maSv", identifier != null ? identifier : "")
                .claim("maKhoa", maKhoa != null ? maKhoa : "")
                .claim("mustChangePassword", mustChangePassword)
                .claim("iatMs", now.toEpochMilli());
        if (sessionId != null && !sessionId.isBlank()) {
            claims.claim("sid", sessionId);
        }
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public Jwt decodeToken(String token) {
        if (jwtDecoder == null) initKeys();
        return jwtDecoder.decode(token);
    }

    public long getExpirationSeconds() {
        return jwtExpirationMs / 1000L;
    }

    public Map<String, Object> getJwks() {
        if (jwkSet == null) initKeys();
        return jwkSet.toJSONObject();
    }
}
