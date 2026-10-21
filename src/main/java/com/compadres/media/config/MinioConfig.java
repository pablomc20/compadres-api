package com.compadres.media.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class MinioConfig {

    @Value("${minio.url}")
    private String url;

    @Value("${minio.access.key}")
    private String accessKey;

    @Value("${minio.secret.key}")
    private String secretKey;

    @Value("${minio.bucket.name}")
    private String bucketName;

    @Bean
    public MinioClient minioClient() {
        log.info("Configurando MinioClient en endpoint: {}", url.trim());
        return MinioClient.builder()
                .endpoint(url.trim())
                .credentials(accessKey.trim(), secretKey.trim())
                .region("us-east-1")
                .build();
    }

    @Bean
    public ApplicationRunner initializeMinioBucket(MinioClient minioClient) {
        return (ApplicationArguments args) -> {
            try {
                boolean bucketExists = minioClient.bucketExists(
                        BucketExistsArgs.builder().bucket(bucketName).build());

                if (!bucketExists) {
                    minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
                    log.info("Bucket de MinIO creado exitosamente: {}", bucketName);
                } else {
                    log.info("Bucket de MinIO verificado: {}", bucketName);
                }
            } catch (Exception e) {
                log.warn("No se pudo verificar o inicializar el bucket de MinIO (¿MinIO no está accesible?): {}", e.getMessage());
            }
        };
    }
}
