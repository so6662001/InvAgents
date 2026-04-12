package com.steelai.service.notify;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class NotifyMessage {
    private Long tenantId;
    private Long userId;
    private String title;
    private String content;
    private String msgType;
    private String linkUrl;
    private String phone;
    private String weworkUserId;
}
