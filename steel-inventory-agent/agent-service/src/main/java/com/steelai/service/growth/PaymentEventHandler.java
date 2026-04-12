package com.steelai.service.growth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.Mentorship;
import com.steelai.domain.entity.ShareRecord;
import com.steelai.domain.mapper.MentorshipMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 付费事件处理器
 * 用户付费购买时，统一触发所有裂变利益分配
 *
 * 调用入口：支付成功回调 / 管理员手动确认付费
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentEventHandler {

    private final ShareService shareService;
    private final MentorshipMapper mentorshipMapper;

    /**
     * 处理用户付费事件
     * @param paidUserId 付费用户ID
     * @param paidTenantId 付费用户租户
     * @param paymentAmount 付费金额（元）
     */
    @Transactional
    public void onPayment(Long paidUserId, Long paidTenantId, BigDecimal paymentAmount) {
        log.info("处理付费事件: userId={}, amount={}", paidUserId, paymentAmount);

        // 1. 邀请奖励：分享者得500积分
        ShareRecord share = shareService.findByInvitee(paidUserId);
        if (share != null && share.getShareCode() != null) {
            shareService.onInviteePaid(share.getShareCode());
            log.info("邀请奖励已发放: 分享者={} 得500积分", share.getSharerUserId());
        }

        // 2. 师徒制：师傅得首付收益（签约额的5%）
        Mentorship mentorship = mentorshipMapper.selectOne(
                new LambdaQueryWrapper<Mentorship>()
                        .eq(Mentorship::getMenteeUserId, paidUserId));
        if (mentorship != null) {
            BigDecimal earning = paymentAmount.multiply(BigDecimal.valueOf(0.05))
                    .setScale(2, RoundingMode.HALF_UP);
            mentorship.setMenteeStatus("PAID");
            BigDecimal cur1 = mentorship.getMentorTotalEarnings() != null
                    ? mentorship.getMentorTotalEarnings() : BigDecimal.ZERO;
            mentorship.setMentorTotalEarnings(cur1.add(earning));
            mentorshipMapper.updateById(mentorship);
            log.info("师徒收益: 师傅={} 获得首付收益¥{}", mentorship.getMentorUserId(), earning);
        }
    }

    /**
     * 处理续费事件
     * @param renewUserId 续费用户ID
     * @param renewAmount 续费金额
     */
    @Transactional
    public void onRenewal(Long renewUserId, BigDecimal renewAmount) {
        log.info("处理续费事件: userId={}, amount={}", renewUserId, renewAmount);

        // 师徒制：师傅得续费收益（续费额的3%，持续3年）
        Mentorship mentorship = mentorshipMapper.selectOne(
                new LambdaQueryWrapper<Mentorship>()
                        .eq(Mentorship::getMenteeUserId, renewUserId));
        if (mentorship != null) {
            mentorship.setMenteeStatus("RENEWED");
            BigDecimal earning = renewAmount.multiply(BigDecimal.valueOf(0.03))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal cur2 = mentorship.getMentorTotalEarnings() != null
                    ? mentorship.getMentorTotalEarnings() : BigDecimal.ZERO;
            mentorship.setMentorTotalEarnings(cur2.add(earning));
            mentorshipMapper.updateById(mentorship);
            log.info("师徒续费收益: 师傅={} 获得¥{}", mentorship.getMentorUserId(), earning);
        }
    }
}
