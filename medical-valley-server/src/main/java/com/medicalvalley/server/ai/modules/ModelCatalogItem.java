package com.medicalvalley.server.ai.modules;

/** kind 仅按服务声明确定，所有服务商与中转统一处理，不猜测模型能力。 */
public record ModelCatalogItem(String id, String name, String kind) {}
