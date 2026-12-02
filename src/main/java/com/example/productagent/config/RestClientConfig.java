package com.example.productagent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Locale;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

@Configuration(proxyBeanMethods = false)
public class RestClientConfig {

    private static final Logger log = LoggerFactory.getLogger(RestClientConfig.class);

    @Bean
    RestClient deepSeekRestClient(
            RestClient.Builder builder,
            DeepSeekProperties properties) {

        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout());
        useWindowsRootCertificatesIfNeeded(httpClientBuilder);
        HttpClient httpClient = httpClientBuilder.build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        return builder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    private void useWindowsRootCertificatesIfNeeded(
            HttpClient.Builder httpClientBuilder) {
        String operatingSystem = System.getProperty("os.name", "")
                .toLowerCase(Locale.ROOT);
        if (!operatingSystem.contains("windows")) {
            return;
        }

        try {
            KeyStore windowsRoot = KeyStore.getInstance("Windows-ROOT");
            windowsRoot.load(null, null);
            TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            trustManagerFactory.init(windowsRoot);

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(
                    null,
                    trustManagerFactory.getTrustManagers(),
                    new SecureRandom());
            httpClientBuilder.sslContext(sslContext);
            log.info("DeepSeek RestClient 使用 Windows 系统根证书库");
        } catch (Exception exception) {
            log.warn(
                    "无法加载 Windows 根证书库，回退到 JDK 默认信任库",
                    exception);
        }
    }
}
