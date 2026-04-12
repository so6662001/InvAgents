package com.steelai.service.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 短信推送通道
 * 预留对接阿里云/腾讯云SMS接口
 */
@Slf4j
@Component
public class SmsChannel implements NotifyChannel {

    @Value("${notify.sms.access-key:}")
    private String accessKey;

    @Value("${notify.sms.secret-key:}")
    private String secretKey;

    @Value("${notify.sms.sign-name:钢贸智能体}")
    private String signName;

    @Override
    public String getChannelCode() { return "SMS"; }

    @Override
    public boolean send(NotifyMessage message) {
        if (accessKey.isEmpty() || message.getPhone() == null) {
            log.debug("短信未配置或无手机号，跳过发送");
            return false;
        }

        try {
            // TODO: 对接阿里云SMS SDK
            // SendSmsRequest request = new SendSmsRequest();
            // request.setPhoneNumbers(message.getPhone());
            // request.setSignName(signName);
            // request.setTemplateCode("SMS_XXXXX");
            // request.setTemplateParam("{\"title\":\"" + message.getTitle() + "\"}");
            // client.sendSms(request);

            log.info("短信发送(模拟): phone={}, title={}", message.getPhone(), message.getTitle());
            return true;
        } catch (Exception e) {
            log.error("短信发送失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean isAvailable(Long tenantId, Long userId) {
        return !accessKey.isEmpty();
    }
}
