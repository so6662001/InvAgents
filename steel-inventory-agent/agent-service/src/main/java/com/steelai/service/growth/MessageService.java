package com.steelai.service.growth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.MessageLog;
import com.steelai.domain.entity.UserPreference;
import com.steelai.domain.mapper.MessageLogMapper;
import com.steelai.domain.mapper.UserPreferenceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageLogMapper logMapper;
    private final UserPreferenceMapper prefMapper;

    /**
     * 发送站内信
     */
    public void sendInApp(Long tenantId, Long userId, String msgType,
                           String title, String content) {
        if (!canSend(tenantId, userId, msgType)) {
            log.debug("消息被频率限制: tenant={}, user={}, type={}", tenantId, userId, msgType);
            return;
        }

        MessageLog msg = new MessageLog();
        msg.setTenantId(tenantId);
        msg.setUserId(userId);
        msg.setChannel("INAPP");
        msg.setMsgType(msgType);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setStatus("SENT");
        msg.setClicked(0);
        msg.setSendTime(LocalDateTime.now());
        msg.setCreateTime(LocalDateTime.now());
        logMapper.insert(msg);
    }

    /**
     * 获取用户站内信列表
     */
    public List<MessageLog> getInbox(Long tenantId, Long userId, int limit) {
        return logMapper.selectList(
                new LambdaQueryWrapper<MessageLog>()
                        .eq(MessageLog::getTenantId, tenantId)
                        .eq(MessageLog::getUserId, userId)
                        .eq(MessageLog::getChannel, "INAPP")
                        .orderByDesc(MessageLog::getSendTime)
                        .last("LIMIT " + limit));
    }

    /**
     * 未读消息数
     */
    public long getUnreadCount(Long tenantId, Long userId) {
        return logMapper.selectCount(
                new LambdaQueryWrapper<MessageLog>()
                        .eq(MessageLog::getTenantId, tenantId)
                        .eq(MessageLog::getUserId, userId)
                        .eq(MessageLog::getChannel, "INAPP")
                        .eq(MessageLog::getStatus, "SENT"));
    }

    /**
     * 标记已读
     */
    public void markRead(Long msgId) {
        MessageLog msg = logMapper.selectById(msgId);
        if (msg != null && "SENT".equals(msg.getStatus())) {
            msg.setStatus("READ");
            msg.setReadTime(LocalDateTime.now());
            logMapper.updateById(msg);
        }
    }

    /**
     * 全部标记已读
     */
    public void markAllRead(Long tenantId, Long userId) {
        List<MessageLog> unread = logMapper.selectList(
                new LambdaQueryWrapper<MessageLog>()
                        .eq(MessageLog::getTenantId, tenantId)
                        .eq(MessageLog::getUserId, userId)
                        .eq(MessageLog::getStatus, "SENT"));
        for (MessageLog m : unread) {
            m.setStatus("READ");
            m.setReadTime(LocalDateTime.now());
            logMapper.updateById(m);
        }
    }

    // ---- 用户偏好 ----

    public UserPreference getPreference(Long tenantId, Long userId) {
        UserPreference pref = prefMapper.selectOne(
                new LambdaQueryWrapper<UserPreference>()
                        .eq(UserPreference::getTenantId, tenantId)
                        .eq(UserPreference::getUserId, userId));
        if (pref == null) {
            pref = new UserPreference();
            pref.setTenantId(tenantId);
            pref.setUserId(userId);
            pref.setDailyReport(1);
            pref.setDepreciationAlert(1);
            pref.setPriceAlert(1);
            pref.setWeeklyReport(1);
            pref.setPreferredChannel("INAPP");
            pref.setPushStartHour(8);
            pref.setPushEndHour(18);
            pref.setNoWeekend(0);
            pref.setCreateTime(LocalDateTime.now());
            pref.setUpdateTime(LocalDateTime.now());
            prefMapper.insert(pref);
        }
        return pref;
    }

    public void updatePreference(UserPreference pref) {
        pref.setUpdateTime(LocalDateTime.now());
        prefMapper.updateById(pref);
    }

    /**
     * 防骚扰：检查是否可发送
     */
    private boolean canSend(Long tenantId, Long userId, String msgType) {
        UserPreference pref = getPreference(tenantId, userId);

        // 免打扰期
        if (pref.getMuteUntil() != null && LocalDate.now().isBefore(pref.getMuteUntil())) return false;

        // 偏好开关
        if ("DAILY_REPORT".equals(msgType) && pref.getDailyReport() != 1) return false;
        if ("DEPRECIATION_ALERT".equals(msgType) && pref.getDepreciationAlert() != 1) return false;
        if ("PRICE_ALERT".equals(msgType) && pref.getPriceAlert() != 1) return false;
        if ("WEEKLY_REPORT".equals(msgType) && pref.getWeeklyReport() != 1) return false;

        // B类消息24小时内限1条
        if ("UPGRADE_GUIDE".equals(msgType)) {
            long recent = logMapper.selectCount(
                    new LambdaQueryWrapper<MessageLog>()
                            .eq(MessageLog::getTenantId, tenantId)
                            .eq(MessageLog::getUserId, userId)
                            .eq(MessageLog::getMsgType, "UPGRADE_GUIDE")
                            .ge(MessageLog::getSendTime, LocalDateTime.now().minusHours(24)));
            if (recent > 0) return false;

            // 连续3条未读则降频
            List<MessageLog> lastThree = logMapper.selectList(
                    new LambdaQueryWrapper<MessageLog>()
                            .eq(MessageLog::getTenantId, tenantId)
                            .eq(MessageLog::getUserId, userId)
                            .eq(MessageLog::getMsgType, "UPGRADE_GUIDE")
                            .orderByDesc(MessageLog::getSendTime)
                            .last("LIMIT 3"));
            if (lastThree.size() >= 3 && lastThree.stream().allMatch(m -> "SENT".equals(m.getStatus()))) {
                return false;
            }
        }

        return true;
    }
}
