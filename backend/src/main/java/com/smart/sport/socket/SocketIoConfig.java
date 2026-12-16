package com.smart.sport.socket;

import io.socket.engineio.server.EngineIoServer;
import io.socket.engineio.server.EngineIoServerOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.socket.server.support.OriginHandshakeInterceptor;

@Configuration
public class SocketIoConfig {

    @Bean(destroyMethod = "shutdown")
    EngineIoServer engineIoServer() {
        // CORS da do Spring Security xu ly cho toan bo ung dung
        return new EngineIoServer(EngineIoServerOptions.newFromDefault().setCorsHandlingDisabled(true));
    }

    @Bean
    ServletRegistrationBean<SocketIoServlet> socketIoServlet(EngineIoServer engine,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) {
        ServletRegistrationBean<SocketIoServlet> registration =
                new ServletRegistrationBean<>(new SocketIoServlet(engine, originCheck(cors)), "/socket.io/*");
        registration.setAsyncSupported(true);
        return registration;
    }

    /**
     * Frontend (Vercel) khac ten mien voi backend (Render). Spring mac dinh chan WebSocket khac ten mien,
     * nen phai mo dung nhung ten mien da duoc phep goi API.
     */
    private static OriginHandshakeInterceptor originCheck(CorsConfigurationSource cors) {
        CorsConfiguration allowed = ((UrlBasedCorsConfigurationSource) cors).getCorsConfigurations().get("/**");
        OriginHandshakeInterceptor check = new OriginHandshakeInterceptor();
        if (allowed.getAllowedOrigins() != null) {
            check.setAllowedOrigins(allowed.getAllowedOrigins());
        }
        if (allowed.getAllowedOriginPatterns() != null) {
            check.setAllowedOriginPatterns(allowed.getAllowedOriginPatterns());
        }
        return check;
    }
}
