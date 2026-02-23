package com.steelai.erp.adapter;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * ERP适配器工厂 - 根据ERP类型获取对应适配器
 */
@Component
public class ErpAdapterFactory {

    private final Map<String, ErpAdapter> adapterMap;

    public ErpAdapterFactory(List<ErpAdapter> adapters) {
        this.adapterMap = adapters.stream()
                .collect(Collectors.toMap(ErpAdapter::getType, Function.identity()));
    }

    public ErpAdapter getAdapter(String erpType) {
        ErpAdapter adapter = adapterMap.get(erpType);
        if (adapter == null) {
            throw new IllegalArgumentException("不支持的ERP类型: " + erpType + "，可用类型: " + adapterMap.keySet());
        }
        return adapter;
    }

    public boolean hasAdapter(String erpType) {
        return adapterMap.containsKey(erpType);
    }
}
