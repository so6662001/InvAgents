package com.steelai.service.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.Tenant;
import com.steelai.domain.mapper.TenantMapper;
import com.steelai.service.location.LocationService;
import com.steelai.service.monitor.InventoryMonitorService;
import com.steelai.service.safety.SafetyStockService;
import com.steelai.service.riskcontrol.RiskControlService;
import com.steelai.service.stats.MonthlyStatsService;
import com.steelai.service.sync.ErpSyncService;
import com.steelai.common.util.RedisLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 库存智能体定时任务调度器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryScheduler {

    private final TenantMapper tenantMapper;
    private final SafetyStockService safetyStockService;
    private final InventoryMonitorService monitorService;
    private final LocationService locationService;
    private final MonthlyStatsService monthlyStatsService;
    private final RiskControlService riskControlService;
    private final ErpSyncService erpSyncService;
    private final RedisLock redisLock;

    /**
     * 每日凌晨0:30 - ERP全量同步（商品+库存）+ 增量同步（近2天单据）
     */
    @Scheduled(cron = "0 30 0 * * ?")
    public void dailyErpSync() {
        if (!redisLock.tryLock("sched:erp_sync", 3600)) { log.info("ERP同步已被其他实例锁定"); return; }
        log.info("========== 开始ERP每日同步任务 ==========");
        forEachTenant(tenant -> {
            if (tenant.getErpType() == null || tenant.getErpType().isEmpty()) return;
            TenantContext.setTenantId(tenant.getId());
            try {
                erpSyncService.fullSync(2);
                log.info("租户[{}]ERP同步完成", tenant.getCompanyName());
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== ERP每日同步任务结束 ==========");
    }

    /**
     * 每2小时 - ERP增量同步（销售+采购单据）
     */
    @Scheduled(cron = "0 0 */2 * * ?")
    public void incrementalErpSync() {
        forEachTenant(tenant -> {
            if (tenant.getErpType() == null || tenant.getErpType().isEmpty()) return;
            TenantContext.setTenantId(tenant.getId());
            try {
                erpSyncService.incrementalSync(4);
            } finally {
                TenantContext.clear();
            }
        });
    }

    /**
     * 每日凌晨1:30 - 风控中心每日计算（区域成交价+健康度+贬值风险）
     */
    @Scheduled(cron = "0 30 1 * * ?")
    public void dailyRiskCalculation() {
        if (!redisLock.tryLock("sched:risk_calc", 3600)) { log.info("风控计算已被其他实例锁定"); return; }
        log.info("========== 开始风控每日计算任务 ==========");
        forEachTenant(tenant -> {
            TenantContext.setTenantId(tenant.getId());
            try {
                riskControlService.runDailyCalculation();
                log.info("租户[{}]风控计算完成", tenant.getCompanyName());
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== 风控每日计算任务结束 ==========");
    }

    /**
     * 每日凌晨2点 - 更新库龄并检测库存状态
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void dailyCheck() {
        if (!redisLock.tryLock("sched:daily_check", 3600)) { log.info("库存检测已被其他实例锁定"); return; }
        log.info("========== 开始每日库存检测任务 ==========");
        forEachTenant(tenant -> {
            TenantContext.setTenantId(tenant.getId());
            try {
                int alerts = monitorService.runFullCheck();
                log.info("租户[{}]库存检测完成，预警数={}", tenant.getCompanyName(), alerts);
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== 每日库存检测任务结束 ==========");
    }

    /**
     * 每月1日凌晨1点 - 汇总上月月度统计（量价联合分析数据源）
     */
    @Scheduled(cron = "0 0 1 1 * ?")
    public void monthlyStatsAggregation() {
        log.info("========== 开始月度统计汇总任务 ==========");
        LocalDate lastMonth = LocalDate.now().minusMonths(1);
        int year = lastMonth.getYear();
        int month = lastMonth.getMonthValue();

        forEachTenant(tenant -> {
            TenantContext.setTenantId(tenant.getId());
            try {
                int count = monthlyStatsService.aggregateMonth(year, month);
                log.info("租户[{}]月度统计汇总完成({}-{})，商品数={}",
                        tenant.getCompanyName(), year, month, count);
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== 月度统计汇总任务结束 ==========");
    }

    /**
     * 每周一凌晨3点 - 重新计算安全库存（v2量价联合版）
     */
    @Scheduled(cron = "0 0 3 ? * MON")
    public void weeklySafetyStockCalc() {
        if (!redisLock.tryLock("sched:safety_calc", 7200)) { log.info("安全库存计算已被其他实例锁定"); return; }
        log.info("========== 开始安全库存周期计算任务 ==========");
        forEachTenant(tenant -> {
            TenantContext.setTenantId(tenant.getId());
            try {
                int count = safetyStockService.calculateAll();
                log.info("租户[{}]安全库存计算完成，商品数={}", tenant.getCompanyName(), count);
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== 安全库存计算任务结束 ==========");
    }

    /**
     * 每周三凌晨4点 - 优化库位建议
     */
    @Scheduled(cron = "0 0 4 ? * WED")
    public void weeklyLocationOptimization() {
        log.info("========== 开始库位优化任务 ==========");
        forEachTenant(tenant -> {
            TenantContext.setTenantId(tenant.getId());
            try {
                int count = locationService.optimizeLocations(null);
                log.info("租户[{}]库位优化完成，建议数={}", tenant.getCompanyName(), count);
            } finally {
                TenantContext.clear();
            }
        });
        log.info("========== 库位优化任务结束 ==========");
    }

    private void forEachTenant(java.util.function.Consumer<Tenant> action) {
        List<Tenant> tenants = tenantMapper.selectList(
                new LambdaQueryWrapper<Tenant>().eq(Tenant::getStatus, 1));
        for (Tenant tenant : tenants) {
            try {
                action.accept(tenant);
            } catch (Exception e) {
                log.error("租户[{}]任务执行异常", tenant.getCompanyName(), e);
            }
        }
    }
}
