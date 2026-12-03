package me.ihqqq.trohub.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vnpay")
public record VnPayProperties(String tmnCode, String hashSecret, String payUrl, String returnUrl, long expireMinutes) {

    public VnPayProperties {
        tmnCode = trimOrNull(tmnCode);
        hashSecret = trimOrNull(hashSecret);
        payUrl = trimOrNull(payUrl);
        returnUrl = trimOrNull(returnUrl);
        if (expireMinutes <= 0) {
            expireMinutes = 15;
        }
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }

    public boolean isConfigured() {
        return notBlank(tmnCode) && notBlank(hashSecret) && notBlank(payUrl) && notBlank(returnUrl);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}