package com.steelai.erp.model;

import lombok.Data;

import java.util.Map;

@Data
public class ErpConnectionConfig {

    /** API基础地址 */
    private String baseUrl;

    /** 认证方式：api_key / oauth / basic */
    private String authType;

    private String apiKey;
    private String username;
    private String password;
    private String clientId;
    private String clientSecret;

    /** 数据库直连配置（部分ERP支持） */
    private String dbUrl;
    private String dbUsername;
    private String dbPassword;

    /** 扩展参数 */
    private Map<String, String> extra;
}
