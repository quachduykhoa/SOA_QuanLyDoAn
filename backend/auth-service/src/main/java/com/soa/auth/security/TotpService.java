package com.soa.auth.security;

import com.soa.auth.dto.AuthDTOs.TotpSetupResponse;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import org.springframework.stereotype.Service;

import java.util.Base64;

@Service
public class TotpService {

    private final SecretGenerator secretGenerator = new DefaultSecretGenerator();
    private final CodeVerifier codeVerifier = new DefaultCodeVerifier(new DefaultCodeGenerator(HashingAlgorithm.SHA1), new SystemTimeProvider());
    private final QrGenerator qrGenerator = new ZxingPngQrGenerator();

    public TotpSetupResponse createSetup(String username) {
        String secret = secretGenerator.generate();
        QrData qrData = new QrData.Builder()
                .label(username)
                .secret(secret)
                .issuer("QNU NCKH")
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
        try {
            String qrBase64 = Base64.getEncoder().encodeToString(qrGenerator.generate(qrData));
            return new TotpSetupResponse(secret, qrBase64, qrData.getUri());
        } catch (QrGenerationException e) {
            throw new IllegalStateException("Không thể tạo mã QR 2FA: " + e.getMessage());
        }
    }

    public boolean verifyCode(String secret, String code) {
        if (secret == null || secret.isBlank() || code == null) return false;
        String clean = code.replaceAll("\\s+", "");
        return clean.matches("\\d{6}") && codeVerifier.isValidCode(secret, clean);
    }
}
