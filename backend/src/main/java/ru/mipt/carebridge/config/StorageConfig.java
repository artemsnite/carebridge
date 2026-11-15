package ru.mipt.carebridge.config;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class StorageConfig {

    @Bean
    S3Client s3Client(
            @Value("${S3_ENDPOINT:http://localhost:3900}") String endpoint,
            @Value("${S3_REGION:garage}") String region,
            @Value("${S3_ACCESS_KEY:GK000000000000000000000000}") String accessKey,
            @Value("${S3_SECRET_KEY:0000000000000000000000000000000000000000000000000000000000000000}") String secretKey
    ) {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(credentials(accessKey, secretKey))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                // SDK ≥ 2.30 по умолчанию шлёт CRC32 в трейлере потокового тела;
                // Garage такую подпись не принимает («Invalid payload signature»)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
    }

    @Bean
    S3Presigner s3Presigner(
            @Value("${S3_PUBLIC_ENDPOINT:${S3_ENDPOINT:http://localhost:3900}}") String endpoint,
            @Value("${S3_REGION:garage}") String region,
            @Value("${S3_ACCESS_KEY:GK000000000000000000000000}") String accessKey,
            @Value("${S3_SECRET_KEY:0000000000000000000000000000000000000000000000000000000000000000}") String secretKey
    ) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(credentials(accessKey, secretKey))
                // как у S3Client: иначе ссылка вида http://carebridge.localhost:3900/…,
                // а Garage без root_domain ищет бакет в пути → NoSuchBucket
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    private StaticCredentialsProvider credentials(String accessKey, String secretKey) {
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(accessKey, secretKey)
        );
    }
}
