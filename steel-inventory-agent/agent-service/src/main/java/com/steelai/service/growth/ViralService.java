package com.steelai.service.growth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ViralService {

    private final GroupBuyMapper groupMapper;
    private final BargainMapper bargainMapper;
    private final MentorshipMapper mentorMapper;
    private final FeatureUnlockMapper unlockMapper;

    // ===== 拼团 =====

    public GroupBuy createGroup(String planType, Long creatorUserId) {
        Map<String, double[]> pricing = Map.of(
                "BASIC", new double[]{9800, 7800, 6800, 5800},
                "PRO", new double[]{29800, 25800, 22800, 19800},
                "ENTERPRISE", new double[]{69800, 59800, 49800, 39800});
        double[] prices = pricing.getOrDefault(planType, pricing.get("PRO"));

        GroupBuy g = new GroupBuy();
        g.setGroupCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        g.setPlanType(planType);
        g.setOriginalPrice(BigDecimal.valueOf(prices[0]));
        g.setGroupPrice(BigDecimal.valueOf(prices[3]));
        g.setMaxMembers(5);
        g.setCurrentMembers(1);
        g.setStatus("OPEN");
        g.setExpireTime(LocalDateTime.now().plusHours(24));
        g.setCreatorUserId(creatorUserId);
        g.setCreateTime(LocalDateTime.now());
        groupMapper.insert(g);
        return g;
    }

    public GroupBuy getGroup(String code) {
        return groupMapper.selectOne(new LambdaQueryWrapper<GroupBuy>().eq(GroupBuy::getGroupCode, code));
    }

    @Transactional
    public void joinGroup(String code, Long userId, Long tenantId, String companyName) {
        GroupBuy g = getGroup(code);
        if (g == null || !"OPEN".equals(g.getStatus())) return;
        if (g.getCurrentMembers() >= g.getMaxMembers()) return;
        g.setCurrentMembers(g.getCurrentMembers() + 1);
        if (g.getCurrentMembers() >= g.getMaxMembers()) g.setStatus("SUCCESS");
        groupMapper.updateById(g);
    }

    /**
     * 如果分享码对应一个开放的拼团，自动加入
     */
    public void joinGroupIfOpen(String code, Long userId, Long tenantId, String companyName) {
        GroupBuy g = getGroup(code);
        if (g != null && "OPEN".equals(g.getStatus())) {
            joinGroup(code, userId, tenantId, companyName);
        }
    }

    public List<GroupBuy> listOpenGroups() {
        return groupMapper.selectList(new LambdaQueryWrapper<GroupBuy>()
                .eq(GroupBuy::getStatus, "OPEN").gt(GroupBuy::getExpireTime, LocalDateTime.now())
                .orderByDesc(GroupBuy::getCreateTime));
    }

    // ===== 砍价 =====

    public Bargain createBargain(Long userId, BigDecimal originalPrice) {
        Bargain b = new Bargain();
        b.setBargainCode(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        b.setUserId(userId);
        b.setOriginalPrice(originalPrice);
        b.setCurrentPrice(originalPrice);
        b.setFloorPrice(originalPrice.multiply(BigDecimal.valueOf(0.5)).setScale(2, RoundingMode.HALF_UP));
        b.setCutCount(0);
        b.setMaxCuts(10);
        b.setStatus("ACTIVE");
        b.setExpireTime(LocalDateTime.now().plusHours(48));
        b.setCreateTime(LocalDateTime.now());
        bargainMapper.insert(b);
        return b;
    }

    public Bargain getBargain(String code) {
        return bargainMapper.selectOne(new LambdaQueryWrapper<Bargain>().eq(Bargain::getBargainCode, code));
    }

    @Transactional
    public BigDecimal helpCut(String code, String helperName) {
        Bargain b = getBargain(code);
        if (b == null || !"ACTIVE".equals(b.getStatus())) return BigDecimal.ZERO;
        if (b.getCutCount() >= b.getMaxCuts()) return BigDecimal.ZERO;
        if (b.getCurrentPrice().compareTo(b.getFloorPrice()) <= 0) return BigDecimal.ZERO;

        // 递减切割金额
        double maxCut = b.getCutCount() == 0 ? 300 : b.getCutCount() <= 2 ? 200 : b.getCutCount() <= 4 ? 150 : 100;
        double remaining = b.getCurrentPrice().subtract(b.getFloorPrice()).doubleValue();
        double actualCut = Math.min(maxCut, remaining);

        b.setCurrentPrice(b.getCurrentPrice().subtract(BigDecimal.valueOf(actualCut)));
        b.setCutCount(b.getCutCount() + 1);
        if (b.getCurrentPrice().compareTo(b.getFloorPrice()) <= 0) {
            b.setCurrentPrice(b.getFloorPrice());
            b.setStatus("COMPLETED");
        }
        bargainMapper.updateById(b);

        return BigDecimal.valueOf(actualCut).setScale(2, RoundingMode.HALF_UP);
    }

    // ===== 师徒 =====

    public void bindMentor(Long mentorUserId, Long menteeUserId, Long menteeTenantId) {
        Mentorship existing = mentorMapper.selectOne(new LambdaQueryWrapper<Mentorship>()
                .eq(Mentorship::getMenteeUserId, menteeUserId));
        if (existing != null) return;

        Mentorship m = new Mentorship();
        m.setMentorUserId(mentorUserId);
        m.setMenteeUserId(menteeUserId);
        m.setMenteeTenantId(menteeTenantId);
        m.setMenteeStatus("TRIAL");
        m.setMentorTotalEarnings(BigDecimal.ZERO);
        m.setCreateTime(LocalDateTime.now());
        mentorMapper.insert(m);
    }

    public List<Mentorship> listMentees(Long mentorUserId) {
        return mentorMapper.selectList(new LambdaQueryWrapper<Mentorship>()
                .eq(Mentorship::getMentorUserId, mentorUserId).orderByDesc(Mentorship::getCreateTime));
    }

    // ===== 功能解锁 =====

    public List<FeatureUnlock> getUnlockProgress(Long userId) {
        List<FeatureUnlock> list = unlockMapper.selectList(
                new LambdaQueryWrapper<FeatureUnlock>().eq(FeatureUnlock::getUserId, userId));
        if (list.isEmpty()) {
            list = initUnlockTasks(userId);
        }
        return list;
    }

    @Transactional
    public void incrementProgress(Long userId, String featureCode) {
        FeatureUnlock fu = unlockMapper.selectOne(new LambdaQueryWrapper<FeatureUnlock>()
                .eq(FeatureUnlock::getUserId, userId).eq(FeatureUnlock::getFeatureCode, featureCode));
        if (fu == null || fu.getUnlocked() == 1) return;
        fu.setTaskProgress(fu.getTaskProgress() + 1);
        if (fu.getTaskProgress() >= fu.getTaskTarget()) {
            fu.setUnlocked(1);
            fu.setUnlockTime(LocalDateTime.now());
        }
        unlockMapper.updateById(fu);
    }

    private List<FeatureUnlock> initUnlockTasks(Long userId) {
        Long tid = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : 0L;
        String[][] tasks = {
                {"safety_view", "安全库存查看", "邀请1位好友注册", "1"},
                {"quickprice_unlimited", "快速查价不限次", "分享算账结果到朋友圈", "1"},
                {"market_history", "市场报价全历史", "邀请2位好友注册", "2"},
                {"weekly_report", "周度使用报告", "连续使用7天+邀请1人", "1"}
        };
        List<FeatureUnlock> list = new ArrayList<>();
        for (String[] t : tasks) {
            FeatureUnlock fu = new FeatureUnlock();
            fu.setTenantId(tid);
            fu.setUserId(userId);
            fu.setFeatureCode(t[0]);
            fu.setFeatureName(t[1]);
            fu.setTaskDesc(t[2]);
            fu.setTaskTarget(Integer.parseInt(t[3]));
            fu.setTaskProgress(0);
            fu.setUnlocked(0);
            fu.setCreateTime(LocalDateTime.now());
            unlockMapper.insert(fu);
            list.add(fu);
        }
        return list;
    }
}
