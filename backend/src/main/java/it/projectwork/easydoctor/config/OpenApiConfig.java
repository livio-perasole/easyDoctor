package it.projectwork.easydoctor.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI easyDoctorOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Easy Doctor API")
                        .version("1.0.0")
                        .description("API per consultare disponibilità e gestire prenotazioni cliniche"))
                .components(new Components().addSecuritySchemes("sessionCookie", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.COOKIE)
                        .name("JSESSIONID")
                        .description("Sessione creata da POST /api/account/login")));
    }
}
