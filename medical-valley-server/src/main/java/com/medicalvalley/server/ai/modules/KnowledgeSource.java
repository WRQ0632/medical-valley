package com.medicalvalley.server.ai.modules;

/** 检索证据，内容和来源由服务端生成，不能由模型编造。 */
public record KnowledgeSource(String kind, String id, String title, String version,
        String location, String excerpt) {}
