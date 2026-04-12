package com.steelai.service.notify;

import com.steelai.service.growth.MessageService;
import com.steelai.domain.entity.UserPreference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 通知分发器 — 按用户偏好选择最优通道发送
 * 优先级：企微 > 站内信 > 短信
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyDispatcher {

    private final List<NotifyChannel> channels;
    private final MessageService messageService;

    private Map<String, NotifyChannel> channelMap;

    private Map<String, NotifyChannel> getChannelMap() {
        if (channelMap == null) {
            channelMap = channels.stream()
                    .collect(Collectors.toMap(NotifyChannel::getChannelCode, Function.identity()));
        }
        return channelMap;
    }

    /**
     * 智能分发：根据用户偏好+通道可用性自动选择
     */
    public boolean dispatch(NotifyMessage message) {
        UserPreference pref = messageService.getPreference(message.getTenantId(), message.getUserId());
        if (pref == null) {
            pref = new UserPreference();
            pref.setPushStartHour(8);
            pref.setPushEndHour(18);
            pref.setNoWeekend(0);
            pref.setPreferredChannel("INAPP");
        }

        // 时段检查
        if (!isInPushWindow(pref)) {
            log.debug("不在推送时段，暂不发送: user={}", message.getUserId());
            return false;
        }

        // 周末检查
        if (pref.getNoWeekend() == 1) {
            int day = LocalDate.now().getDayOfWeek().getValue();
            if (day >= 6) {
                log.debug("周末免打扰，跳过: user={}", message.getUserId());
                return false;
            }
        }

        // 免打扰期检查
        if (pref.getMuteUntil() != null && LocalDate.now().isBefore(pref.getMuteUntil())) {
            log.debug("免打扰期内，跳过: user={}", message.getUserId());
            return false;
        }

        // 按偏好通道优先
        String preferred = pref.getPreferredChannel();
        if (preferred != null && trySend(preferred, message)) return true;

        // 降级发送：WEWORK → INAPP → SMS
        String[] fallback = {"WEWORK", "INAPP", "SMS"};
        for (String ch : fallback) {
            if (ch.equals(preferred)) continue;
            if (trySend(ch, message)) return true;
        }

        log.warn("所有通道发送失败: user={}", message.getUserId());
        return false;
    }

    /**
     * 指定通道发送
     */
    public boolean sendVia(String channelCode, NotifyMessage message) {
        return trySend(channelCode, message);
    }

    private boolean trySend(String channelCode, NotifyMessage message) {
        NotifyChannel channel = getChannelMap().get(channelCode);
        if (channel == null) return false;
        if (!channel.isAvailable(message.getTenantId(), message.getUserId())) return false;
        return channel.send(message);
    }

    private boolean isInPushWindow(UserPreference pref) {
        int hour = LocalTime.now().getHour();
        int start = pref.getPushStartHour() != null ? pref.getPushStartHour() : 8;
        int end = pref.getPushEndHour() != null ? pref.getPushEndHour() : 18;
        return hour >= start && hour < end;
    }
}
