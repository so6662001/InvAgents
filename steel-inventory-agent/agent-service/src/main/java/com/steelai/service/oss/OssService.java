package com.steelai.service.oss;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 阿里云OSS服务封装
 * 协议文件和授权快照的上传/下载/哈希
 */
@Slf4j
@Service
public class OssService {

    @Value("${oss.endpoint:oss-cn-hangzhou.aliyuncs.com}")
    private String endpoint;

    @Value("${oss.bucket:steel-inventory-agreements}")
    private String bucket;

    @Value("${oss.access-key-id:}")
    private String accessKeyId;

    @Value("${oss.access-key-secret:}")
    private String accessKeySecret;

    @Value("${oss.base-path:agreements/}")
    private String basePath;

    @Value("${oss.consent-path:consent-snapshots/}")
    private String consentPath;

    /**
     * 上传协议文件到OSS
     */
    public String uploadAgreement(String code, String version, String filename, String content) {
        String key = basePath + code + "/" + version + "/" + filename;
        return upload(key, content);
    }

    /**
     * 上传授权快照到OSS
     */
    public String uploadConsentSnapshot(Long tenantId, String filename, String jsonContent) {
        String key = consentPath + "tenant_" + tenantId + "/" + filename;
        return upload(key, jsonContent);
    }

    /**
     * 从OSS下载文件内容
     */
    public String download(String ossUrl) {
        if (ossUrl == null || ossUrl.isEmpty()) return null;
        try {
            // 如果配置了OSS SDK则用SDK，这里用HTTP兜底
            URL url = new URL(ossUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(10000);
            if (conn.getResponseCode() == 200) {
                return new String(conn.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            log.error("OSS下载失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 计算SHA256哈希
     */
    public String computeHash(String content) {
        if (content == null) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return "sha256:" + hex;
        } catch (Exception e) {
            log.error("哈希计算失败: {}", e.getMessage());
            return "";
        }
    }

    private String upload(String key, String content) {
        if (accessKeyId.isEmpty()) {
            // OSS未配置时，模拟返回本地路径
            log.info("OSS未配置，模拟上传: key={}", key);
            return "local://" + key;
        }

        try {
            // TODO: 集成阿里云OSS SDK
            // OSSClient client = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
            // client.putObject(bucket, key, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
            // client.shutdown();
            // return "https://" + bucket + "." + endpoint + "/" + key;

            log.info("OSS上传(模拟): bucket={}, key={}, size={}bytes", bucket, key, content.length());
            return "https://" + bucket + "." + endpoint + "/" + key;
        } catch (Exception e) {
            log.error("OSS上传失败: {}", e.getMessage());
            return null;
        }
    }
}
