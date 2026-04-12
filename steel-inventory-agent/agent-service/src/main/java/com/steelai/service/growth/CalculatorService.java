package com.steelai.service.growth;

import com.steelai.common.tenant.TenantContext;
import com.steelai.domain.entity.CalculatorResult;
import com.steelai.domain.mapper.CalculatorResultMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CalculatorService {

    private final CalculatorResultMapper resultMapper;

    public CalculatorResult calculate(CalcInput input) {
        double stock = input.getStockQty();
        double purchase = input.getMonthlyPurchase();
        int suppliers = input.getSupplierCount();
        int trips = input.getMonthlyTrips();

        double savePriceDrop = stock * 100 * 3.0 / 30 * 0.5 * 12;
        double saveComparison = purchase * 15 * 12;
        double saveFreight = trips * 1237 * 0.20 * 12;
        double saveEfficiency = 3.9 * 4 * 50 * 12;
        double totalSave = savePriceDrop + saveComparison + saveFreight + saveEfficiency;

        String plan;
        double cost;
        if (stock <= 1000 && suppliers <= 3) { plan = "BASIC"; cost = 9800; }
        else if (stock <= 5000 && suppliers <= 10) { plan = "PRO"; cost = 29800; }
        else { plan = "ENTERPRISE"; cost = 69800; }

        double roi = cost > 0 ? totalSave / cost : 0;
        int paybackDays = totalSave > 0 ? (int) Math.ceil(365.0 / roi) : 365;

        CalculatorResult r = new CalculatorResult();
        r.setTenantId(TenantContext.getTenantId() != null ? TenantContext.getTenantId() : 0L);
        r.setUserId(input.getUserId());
        r.setStockQty(bd(stock));
        r.setMonthlyPurchase(bd(purchase));
        r.setSupplierCount(suppliers);
        r.setMonthlyTrips(trips);
        r.setSavePriceDrop(bd(savePriceDrop));
        r.setSaveComparison(bd(saveComparison));
        r.setSaveFreight(bd(saveFreight));
        r.setSaveEfficiency(bd(saveEfficiency));
        r.setTotalSave(bd(totalSave));
        r.setRecommendedPlan(plan);
        r.setPlanCost(bd(cost));
        r.setRoi(BigDecimal.valueOf(roi).setScale(1, RoundingMode.HALF_UP));
        r.setPaybackDays(paybackDays);
        r.setCreateTime(LocalDateTime.now());
        resultMapper.insert(r);
        return r;
    }

    private BigDecimal bd(double v) { return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP); }

    @Data
    public static class CalcInput {
        private double stockQty;
        private double monthlyPurchase;
        private int supplierCount;
        private int monthlyTrips;
        private String userId;
    }
}
