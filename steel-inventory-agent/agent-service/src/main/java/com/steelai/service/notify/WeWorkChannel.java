package com.steelai.service.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * 企业微信推送通道
 * 对接企微应用消息API
 */
@Slf4j
@Component
public class WeWorkChannel implements NotifyChannel {

    @Value("${notify.wework.corp-id:}")
    private String corpId;

    @Value("${notify.wework.agent-id:}")
    private String agentId;

    @Value("${notify.wework.secret:}")
    private String secret;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    public String getChannelCode() { return "WEWORK"; }

    @Override
    public boolean send(NotifyMessage message) {
        if (corpId.isEmpty() || secret.isEmpty()) {
            log.debug("企微未配置，跳过发送");
            return false;
        }

        try {
            String token = getAccessToken();
            if (token == null) return false;

            String url = "https://qyapi.weixin.qq.com/cgi-bin/message/send?access_token=" + token;

            Map<String, Object> body = new HashMap<>();
            body.put("touser", message.getWeworkUserId() != null ? message.getWeworkUserId() : "@all");
            body.put("msgtype", "text");
            body.put("agentid", agentId);

            Map<String, String> text = new HashMap<>();
            text.put("content", message.getTitle() + "\n" + message.getContent());
            body.put("text", text);

            restTemplate.postForObject(url, body, String.class);
            log.info("企微消息发送成功: userId={}", message.getUserId());
            return true;
        } catch (Exception e) {
            log.error("企微消息发送失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean isAvailable(Long tenantId, Long userId) {
        return !corpId.isEmpty() && !secret.isEmpty();
    }

    private String getAccessToken() {
        try {
            String url = String.format(
                    "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=%s&corpsecret=%s",
                    corpId, secret);
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restTemplate.getForObject(url, Map.class);
            return resp != null ? (String) resp.get("access_token") : null;
        } catch (Exception e) {
            log.error("获取企微token失败: {}", e.getMessage());
            return null;
        }
    }
}
