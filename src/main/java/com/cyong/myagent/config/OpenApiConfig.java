package com.cyong.myagent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI myAgentOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("my-agent API")
                        .version("v0.1")
                        .description("桌面随宠 Java 面试助手接口文档"));
    }
}
