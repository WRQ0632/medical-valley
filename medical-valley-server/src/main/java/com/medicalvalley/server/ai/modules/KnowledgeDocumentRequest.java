package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record KnowledgeDocumentRequest(
        @NotBlank @Size(max = 128) String title,
        @NotBlank @Size(max = 64) String category,
        @NotBlank @Size(max = 32) String version,
        @Pattern(regexp = "public|internal") @NotBlank String visibility) {}
