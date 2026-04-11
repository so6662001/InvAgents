package com.steelai.algorithm.safety;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 安全库存算法可调参数配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "safety")
public class SafetyStockConfig {

    /** 历史数据回溯年数，默认3 */
    private int historyYears = 3;

    /** 近3年权重，近→远 */
    private double[] yearWeights = {3.0, 2.0, 1.0};

    /** 组合波动率中：近期波动权重 */
    private double recentWeight = 0.5;
    /** 组合波动率中：历史真实需求波动权重 */
    private double historicalWeight = 0.3;
    /** 组合波动率中：价格不确定性权重 */
    private double priceUncertaintyWeight = 0.2;

    /** 趋势灵敏度 β */
    private double trendSensitivity = 0.3;
    /** 趋势系数下限 */
    private double trendMin = 0.8;
    /** 趋势系数上限 */
    private double trendMax = 1.3;

    /** 默认服务水平 */
    private double serviceLevel = 0.95;

    /** 最低安全天数 */
    private int minSafetyDays = 3;

    /** 默认每次订货成本(元) */
    private double defaultOrderCost = 500;

    /** 价格情境分界线：急跌|温跌|平稳|温涨|急涨 (%) */
    private double[] scenarioThresholds = {-5.0, -1.0, 1.0, 5.0};

    /** P1-P5的默认需求还原系数 */
    private double[] scenarioRestoreFactors = {0.65, 0.85, 1.0, 1.10, 1.0};

    /** P1-P5的情境权重（用于历史数据加权时） */
    private double[] scenarioWeights = {0.5, 0.8, 1.5, 0.8, 0.5};

    /** 当前价格情境的前瞻修正系数 P1-P5 */
    private double[] currentScenarioFactors = {1.15, 1.05, 1.0, 0.90, 0.80};

    /** 品类默认价格-需求弹性系数 γ（价格变1%时需求变多少%） */
    private Map<String, Double> defaultElasticity = Map.of(
            "螺纹钢", -0.8,
            "线材", -0.8,
            "热轧卷板", -1.0,
            "冷轧卷板", -1.1,
            "中厚板", -0.4,
            "型钢", -0.4,
            "管材", -0.6,
            "不锈钢", -1.2
    );

    /** 默认弹性系数（无品类匹配时） */
    private double defaultElasticityFallback = -0.8;

    public double getElasticity(String category) {
        if (category == null) return defaultElasticityFallback;
        return defaultElasticity.getOrDefault(category, defaultElasticityFallback);
    }
}
