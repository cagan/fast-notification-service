package com.fastnotification.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenAPIConfig {

    @Bean
    public OpenAPI fastNotificationOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("Fast Notification API")
                        .description("Fast Notification Service API Documentation")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("Support")
                                .email("support@fastnotification.com")
                                .url("https://fastnotification.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}
