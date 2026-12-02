package me.ihqqq.trohub.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "google")
public record GoogleProperties(List<String> clientIds) {

    public GoogleProperties {
        clientIds = clientIds == null
                ? List.of()
                : clientIds.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public boolean isConfigured() {
        return !clientIds.isEmpty();
    }
}