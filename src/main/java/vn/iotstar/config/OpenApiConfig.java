package vn.iotstar.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI categoryApiOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Category & Product CRUD RESTful API")
                        .version("1.0.0")
                        .description("API quản lý Category và Product trên Spring Boot 3.1.5 với Swagger 3 (OpenAPI 3)"))
                .servers(List.of(new Server().url("http://localhost:8082").description("Local Server")));
    }
}
