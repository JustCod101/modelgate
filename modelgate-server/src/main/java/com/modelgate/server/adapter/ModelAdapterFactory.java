package com.modelgate.server.adapter;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 模型适配器工厂 — 根据协议类型获取对应的适配器实例
 */
@Component
public class ModelAdapterFactory {

    private final Map<String, ModelAdapter> adapterMap;

    public ModelAdapterFactory(List<ModelAdapter> adapters) {
        this.adapterMap = adapters.stream()
            .collect(Collectors.toMap(ModelAdapter::supportedProtocol, Function.identity()));
    }

    /**
     * 根据协议类型获取适配器
     *
     * @param protocolType 协议类型：OPENAI_COMPATIBLE / DASHSCOPE / QIANFAN / CUSTOM
     * @return 对应的适配器实例
     * @throws IllegalArgumentException 不支持的协议类型
     */
    public ModelAdapter getAdapter(String protocolType) {
        ModelAdapter adapter = adapterMap.get(protocolType);
        if (adapter == null) {
            throw new IllegalArgumentException("不支持的协议类型: " + protocolType);
        }
        return adapter;
    }
}
