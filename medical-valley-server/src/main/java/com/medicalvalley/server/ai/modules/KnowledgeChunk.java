package com.medicalvalley.server.ai.modules;

public record KnowledgeChunk(long id, long documentId, int ordinal, String location, String content) {}
