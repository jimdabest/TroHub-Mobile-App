package me.ihqqq.trohub.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.trohub.configuration.GoogleProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Optional;

@Component
@Slf4j
public class GoogleTokenVerifier {

    public record GoogleIdentity(String email, boolean emailVerified, String name) {
    }

    private final GoogleProperties properties;
    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(GoogleProperties properties) {
        this.properties = properties;
        this.verifier = properties.isConfigured()
                ? new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(properties.clientIds())
                .build()
                : null;
    }

    public boolean isConfigured() {
        return verifier != null;
    }

    public Optional<GoogleIdentity> verify(String idTokenString) {
        if (verifier == null) {
            return Optional.empty();
        }
        try {
            GoogleIdToken idToken = verifier.verify(idTokenString);
            if (idToken == null) {
                log.warn("Google ID token không hợp lệ (sai chữ ký, audience hoặc đã hết hạn)");
                return Optional.empty();
            }
            GoogleIdToken.Payload payload = idToken.getPayload();
            String name = payload.get("name") instanceof String s ? s : null;
            return Optional.of(new GoogleIdentity(
                    payload.getEmail(),
                    Boolean.TRUE.equals(payload.getEmailVerified()),
                    name));
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            log.warn("Không xác thực được Google ID token: {}", e.toString());
            return Optional.empty();
        }
    }
}