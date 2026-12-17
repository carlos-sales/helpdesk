package com.carlos.helpdesk.shared.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    // Em produção, o relógio real (UTC). Nos testes, um relógio fixo controlado pelo teste.
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
