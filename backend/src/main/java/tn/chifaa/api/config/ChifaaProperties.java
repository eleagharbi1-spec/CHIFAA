package tn.chifaa.api.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Réglages propres à CHIFAA (section « chifaa » de application.yml). */
@Validated
@ConfigurationProperties(prefix = "chifaa")
public record ChifaaProperties(
        @NotNull @Size(min = 32, message = "32 caractères minimum") String encryptionKey,
        @NotNull Jwt jwt,
        @NotNull Otp otp,
        @NotNull String consentVersion,
        @NotNull Chat chat) {

    public record Jwt(
            @NotNull @Size(min = 32, message = "32 caractères minimum") String secret,
            @NotNull Duration userTtl,
            @NotNull Duration staffTtl) {
    }

    public record Otp(@NotNull Duration ttl, int maxAttempts, boolean exposeCode) {
    }

    /**
     * @param helpResources ressources fournies par l'équipe CHIFAA, au format « Nom|Téléphone »
     */
    public record Chat(List<String> distressKeywords, List<String> medicalKeywords,
                       List<String> helpResources) {

        public Chat {
            distressKeywords = distressKeywords == null ? List.of() : List.copyOf(distressKeywords);
            medicalKeywords = medicalKeywords == null ? List.of() : List.copyOf(medicalKeywords);
            helpResources = helpResources == null ? List.of() : List.copyOf(helpResources);
        }
    }
}
