package com.steelai.service.analytics;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.steelai.domain.entity.*;
import com.steelai.domain.mapper.AnalyticsEventMapper;
import com.steelai.domain.mapper.AnalyticsPageViewMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsPageViewMapper pvMapper;
    private final AnalyticsEventMapper eventMapper;

    @Async
    public void batchSave(Long tenantId, String userId, List<Map<String, Object>> items) {
        for (Map<String, Object> item : items) {
            try {
                String type = (String) item.get("type");
                if ("page_view".equals(type)) {
                    AnalyticsPageView pv = new AnalyticsPageView();
                    pv.setTenantId(tenantId);
                    pv.setUserId(userId);
                    pv.setPagePath((String) item.get("pagePath"));
                    pv.setPageName((String) item.get("pageName"));
                    pv.setFromPath((String) item.get("fromPath"));
                    pv.setDeviceType((String) item.get("deviceType"));
                    pv.setDuration(item.get("duration") != null ? ((Number) item.get("duration")).intValue() : 0);
                    pv.setEnterTime(LocalDateTime.now().minusSeconds(pv.getDuration()));
                    pv.setLeaveTime(LocalDateTime.now());
                    pv.setCreateDate(LocalDate.now());
                    pvMapper.insert(pv);
                } else if ("event".equals(type)) {
                    AnalyticsEvent ev = new AnalyticsEvent();
                    ev.setTenantId(tenantId);
                    ev.setUserId(userId);
                    ev.setPagePath((String) item.get("pagePath"));
                    ev.setEventType((String) item.get("eventType"));
                    ev.setEventName((String) item.get("eventName"));
                    ev.setEventTarget((String) item.get("eventTarget"));
                    ev.setEventParams(item.get("eventParams") != null ? item.get("eventParams").toString() : null);
                    ev.setEventTime(LocalDateTime.now());
                    ev.setCreateDate(LocalDate.now());
                    eventMapper.insert(ev);
                }
            } catch (Exception e) {
                log.warn("埋点数据保存失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 页面热度报表
     */
    public List<Map<String, Object>> getPageHeatmap(Long tenantId, LocalDate start, LocalDate end) {
        List<AnalyticsPageView> views = pvMapper.selectList(
                new LambdaQueryWrapper<AnalyticsPageView>()
                        .eq(tenantId != null && tenantId > 0, AnalyticsPageView::getTenantId, tenantId)
                        .between(AnalyticsPageView::getCreateDate, start, end));

        Map<String, List<AnalyticsPageView>> grouped = views.stream()
                .collect(Collectors.groupingBy(v -> v.getPagePath() != null ? v.getPagePath() : "unknown"));

        List<Map<String, Object>> results = new ArrayList<>();
        for (Map.Entry<String, List<AnalyticsPageView>> entry : grouped.entrySet()) {
            List<AnalyticsPageView> pvs = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("pagePath", entry.getKey());
            row.put("pageName", pvs.get(0).getPageName());
            row.put("pv", pvs.size());
            row.put("uv", pvs.stream().map(AnalyticsPageView::getUserId).distinct().count());
            row.put("avgDuration", pvs.stream().mapToInt(v -> v.getDuration() != null ? v.getDuration() : 0).average().orElse(0));
            row.put("bounceRate", pvs.stream().filter(v -> v.getDuration() != null && v.getDuration() < 5).count() * 100.0 / pvs.size());
            row.put("pcCount", pvs.stream().filter(v -> "PC".equals(v.getDeviceType())).count());
            row.put("h5Count", pvs.stream().filter(v -> "H5".equals(v.getDeviceType())).count());
            results.add(row);
        }
        results.sort((a, b) -> Integer.compare((int) b.get("pv"), (int) a.get("pv")));
        return results;
    }

    /**
     * 功能使用排行
     */
    public List<Map<String, Object>> getFeatureRanking(Long tenantId, LocalDate start, LocalDate end) {
        List<AnalyticsEvent> events = eventMapper.selectList(
                new LambdaQueryWrapper<AnalyticsEvent>()
                        .eq(tenantId != null && tenantId > 0, AnalyticsEvent::getTenantId, tenantId)
                        .between(AnalyticsEvent::getCreateDate, start, end));

        Map<String, List<AnalyticsEvent>> grouped = events.stream()
                .collect(Collectors.groupingBy(e -> e.getEventName() != null ? e.getEventName() : "unknown"));

        List<Map<String, Object>> results = new ArrayList<>();
        for (Map.Entry<String, List<AnalyticsEvent>> entry : grouped.entrySet()) {
            List<AnalyticsEvent> evs = entry.getValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("eventName", entry.getKey());
            row.put("triggerCount", evs.size());
            row.put("userCount", evs.stream().map(AnalyticsEvent::getUserId).distinct().count());
            row.put("pagePath", evs.get(0).getPagePath());
            results.add(row);
        }
        results.sort((a, b) -> Integer.compare((int) b.get("triggerCount"), (int) a.get("triggerCount")));
        return results;
    }

    /**
     * 用户活跃分析
     */
    public Map<String, Object> getUserActivity(Long tenantId, LocalDate start, LocalDate end) {
        List<AnalyticsPageView> views = pvMapper.selectList(
                new LambdaQueryWrapper<AnalyticsPageView>()
                        .eq(tenantId != null && tenantId > 0, AnalyticsPageView::getTenantId, tenantId)
                        .between(AnalyticsPageView::getCreateDate, start, end));

        Map<LocalDate, Long> dailyUv = views.stream()
                .collect(Collectors.groupingBy(AnalyticsPageView::getCreateDate,
                        Collectors.collectingAndThen(
                                Collectors.mapping(AnalyticsPageView::getUserId, Collectors.toSet()),
                                Set::size)))
                .entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> (long) e.getValue()));

        long totalUsers = views.stream().map(AnalyticsPageView::getUserId).distinct().count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dailyUv", dailyUv);
        result.put("totalUsers", totalUsers);
        result.put("avgDau", dailyUv.isEmpty() ? 0 : dailyUv.values().stream().mapToLong(Long::longValue).average().orElse(0));
        result.put("totalPv", views.size());
        return result;
    }
}
