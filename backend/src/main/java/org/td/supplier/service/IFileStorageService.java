package org.td.supplier.service;

import java.io.InputStream;

/**
 * 对象存储：供应商资质文件上传与预签名下载。
 */
public interface IFileStorageService {

    /**
     * 上传并返回对象键。
     */
    String upload(InputStream inputStream, long size, String contentType, String originalFilename);

    /**
     * 生成预签名下载地址，有效期取配置 td.minio.presign-minutes（默认 15 分钟）。
     */
    String presignedUrl(String objectKey);
}
