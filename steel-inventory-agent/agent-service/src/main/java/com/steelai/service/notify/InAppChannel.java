package com.steelai.service.notify;

import com.steelai.service.growth.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InAppChannel implements NotifyChannel {

    private final MessageService messageService;

    @Override
    public String getChannelCode() { return "INAPP"; }

    @Override
    public boolean send(NotifyMessage message) {
        try {
            messageService.sendInApp(message.getTenantId(), message.getUserId(),
                    message.getMsgType(), message.getTitle(), message.getContent());
            return true;
        } catch (Exception e) {
            log.error("站内信发送失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean isAvailable(Long tenantId, Long userId) {
        return true;
    }
}
