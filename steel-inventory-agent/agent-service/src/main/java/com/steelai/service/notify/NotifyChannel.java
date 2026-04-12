package com.steelai.service.notify;

/**
 * 通知通道接口 — 所有推送通道统一实现此接口
 */
public interface NotifyChannel {

    String getChannelCode();

    boolean send(NotifyMessage message);

    boolean isAvailable(Long tenantId, Long userId);
}
