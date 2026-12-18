package it.projectwork.easydoctor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TimeConfig {

    @Bean
    Clock applicationClock() {
        return Clock.system(ZoneId.of("Europe/Rome"));
    }
}
