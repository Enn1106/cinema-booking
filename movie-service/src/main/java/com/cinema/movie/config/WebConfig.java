package com.cinema.movie.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Phục vụ ảnh poster tại /api/posters/<tên tệp> (đi qua API Gateway, công khai). */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final DataDir dir;

    public WebConfig(DataDir dir) {
        this.dir = dir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/api/posters/**")
                .addResourceLocations(dir.posterDir().toUri().toString())
                .setCachePeriod(600);
    }
}
