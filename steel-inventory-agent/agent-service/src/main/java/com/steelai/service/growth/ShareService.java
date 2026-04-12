package com.steelai.service.growth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.ShareRecord;
import com.steelai.domain.mapper.ShareRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShareService {

    private final ShareRecordMapper shareMapper;

    public ShareRecord createShare(Long sharerUserId, Long sharerTenantId,
                                    String templateCode, String shareType) {
        ShareRecord r = new ShareRecord();
        r.setShareCode(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        r.setSharerUserId(sharerUserId);
        r.setSharerTenantId(sharerTenantId);
        r.setTemplateCode(templateCode);
        r.setShareType(shareType);
        r.setShareUrl("/s/" + r.getShareCode());
        r.setInviteeStatus("CREATED");
        r.setSharerPoints(0);
        r.setInviteePoints(0);
        r.setCreateTime(LocalDateTime.now());
        shareMapper.insert(r);
        return r;
    }

    public ShareRecord getByCode(String code) {
        return shareMapper.selectOne(
                new LambdaQueryWrapper<ShareRecord>().eq(ShareRecord::getShareCode, code));
    }

    /**
     * 被邀请人注册成功：双方各得100积分
     */
    public void onInviteeRegistered(String shareCode, Long inviteeUserId, Long inviteeTenantId) {
        ShareRecord r = getByCode(shareCode);
        if (r == null || !"CREATED".equals(r.getInviteeStatus()) && !"CLICKED".equals(r.getInviteeStatus())) return;

        r.setInviteeUserId(inviteeUserId);
        r.setInviteeTenantId(inviteeTenantId);
        r.setInviteeStatus("REGISTERED");

        // 分享者+100
        r.setSharerPoints(r.getSharerPoints() + 100);
        callPointsApi(r.getSharerUserId(), 100, "邀请好友注册", "INVITE_REGISTER");

        // 注册者+100
        r.setInviteePoints(r.getInviteePoints() + 100);
        callPointsApi(inviteeUserId, 100, "受邀注册奖励", "INVITEE_REGISTER");

        shareMapper.updateById(r);
    }

    /**
     * 被邀请人付费：分享者得500积分 + 师徒制首付收益
     */
    public void onInviteePaid(String shareCode) {
        ShareRecord r = getByCode(shareCode);
        if (r == null || "PAID".equals(r.getInviteeStatus())) return;

        r.setInviteeStatus("PAID");
        r.setSharerPoints(r.getSharerPoints() + 500);
        callPointsApi(r.getSharerUserId(), 500, "邀请好友购买", "INVITE_PURCHASE");

        shareMapper.updateById(r);

        log.info("付费裂变触发: 分享者={} 获得500积分, 被邀请人={}", r.getSharerUserId(), r.getInviteeUserId());
    }

    /**
     * 根据被邀请人userId查找对应的分享码（用于付费时回溯分享关系）
     */
    public ShareRecord findByInvitee(Long inviteeUserId) {
        return shareMapper.selectOne(
                new LambdaQueryWrapper<ShareRecord>()
                        .eq(ShareRecord::getInviteeUserId, inviteeUserId)
                        .orderByDesc(ShareRecord::getCreateTime)
                        .last("LIMIT 1"));
    }

    public List<ShareRecord> listBySharer(Long sharerUserId) {
        return shareMapper.selectList(
                new LambdaQueryWrapper<ShareRecord>()
                        .eq(ShareRecord::getSharerUserId, sharerUserId)
                        .orderByDesc(ShareRecord::getCreateTime));
    }

    private void callPointsApi(Long userId, int points, String reason, String bizType) {
        // TODO: 对接积分系统API
        // POST {积分系统baseUrl}/api/points/add
        // Body: { userId, points, reason, bizType, source: "steel_inventory_agent" }
        log.info("积分API调用: userId={}, points={}, reason={}, bizType={}", userId, points, reason, bizType);
    }
}
