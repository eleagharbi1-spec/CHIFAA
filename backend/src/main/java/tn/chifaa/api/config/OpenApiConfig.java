package tn.chifaa.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Description de l'API pour /v3/api-docs et Swagger UI (bouton « Authorize » avec le jeton). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI chifaaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("CHIFAA API")
                        .version("0.1.0")
                        .description("API de l'application CHIFAA et de son back-office. Données fictives "
                                + "uniquement. Aucune route ne pose de diagnostic ni n'indique de posologie."))
                .components(new Components().addSecuritySchemes("jeton", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("jeton"));
    }
}
