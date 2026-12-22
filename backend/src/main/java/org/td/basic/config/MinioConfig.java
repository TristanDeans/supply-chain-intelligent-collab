package org.td.basic.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MinIO 客户端：供应商资质文件存对象存储，库里只存 object_key。
 */
@Configuration
public class MinioConfig {

    @Value("${td.minio.endpoint}")
    private String endpoint;

    @Value("${td.minio.access-key}")
    private String accessKey;

    @Value("${td.minio.secret-key}")
    private String secretKey;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
