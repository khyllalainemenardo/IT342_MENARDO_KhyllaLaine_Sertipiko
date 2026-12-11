package edu.cit.sertipiko.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.time.Duration;

/**
 * Connect and read timeouts for every outbound call (Brevo, Google Drive, reCAPTCHA). Without
 * them a slow or unreachable service could hold a request thread or the delivery job forever.
 */
@Configuration
public class HttpClientConfig {

    @Bean
    public RestClientCustomizer outboundTimeouts(
            @Value("${app.http.connect-timeout:5s}") Duration connectTimeout,
            @Value("${app.http.read-timeout:20s}") Duration readTimeout) {
        return builder -> {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(connectTimeout);
            factory.setReadTimeout(readTimeout);
            builder.requestFactory(factory);
        };
    }
}
