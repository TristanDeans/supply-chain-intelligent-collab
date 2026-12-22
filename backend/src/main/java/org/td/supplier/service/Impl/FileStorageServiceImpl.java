package org.td.supplier.service.Impl;

import cn.hutool.core.util.IdUtil;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.td.supplier.service.IFileStorageService;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

@Service
public class FileStorageServiceImpl implements IFileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageServiceImpl.class);

    @Autowired
    private MinioClient minioClient;

    @Value("${td.minio.bucket}")
    private String bucket;

    @Value("${td.minio.presign-minutes:15}")
    private int presignMinutes;

    /** 懒建桶：首次上传时确认桶存在，避免启动时强依赖 MinIO。 */
    private volatile boolean bucketReady = false;

    @Override
    public String upload(InputStream inputStream, long size, String contentType, String originalFilename) {
        ensureBucket();
        String objectKey = "supplier/" + LocalDate.now() + "/" + IdUtil.fastSimpleUUID() + suffix(originalFilename);
        try {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(inputStream, size, -1)
                    .contentType(contentType == null ? "application/octet-stream" : contentType)
                    .build());
            return objectKey;
        } catch (Exception e) {
            log.error("上传文件到 MinIO 失败：{}", objectKey, e);
            throw new RuntimeException("文件上传失败：" + e.getMessage());
        }
    }

    @Override
    public String presignedUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        try {
            return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry(presignMinutes, TimeUnit.MINUTES)
                    .build());
        } catch (Exception e) {
            log.warn("生成预签名地址失败：{}", objectKey, e);
            return null;
        }
    }

    private void ensureBucket() {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }
            try {
                boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
                if (!exists) {
                    minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                }
                bucketReady = true;
            } catch (Exception e) {
                throw new RuntimeException("对象存储不可用，请确认 MinIO 已启动：" + e.getMessage());
            }
        }
    }

    private String suffix(String filename) {
        if (filename == null) {
            return "";
        }
        int index = filename.lastIndexOf('.');
        if (index < 0 || index == filename.length() - 1) {
            return "";
        }
        return filename.substring(index).toLowerCase();
    }
}
