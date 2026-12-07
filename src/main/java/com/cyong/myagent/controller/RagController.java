package com.cyong.myagent.controller;

import com.cyong.myagent.application.RagKnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rag")
@Tag(name = "RAG 知识库", description = "测试向量知识库召回效果")
public class RagController {
    private final RagKnowledgeService ragKnowledgeService;
    public RagController(RagKnowledgeService ragKnowledgeService) {
        this.ragKnowledgeService = ragKnowledgeService;
    }

    @GetMapping("/status")
    @Operation(summary = "查看本地知识与向量索引状态")
    public KnowledgeStatus status() {
        int count = ragKnowledgeService.knowledgeCount();
        return new KnowledgeStatus(count, count > 0, ragKnowledgeService.isVectorReady());
    }
    public record KnowledgeStatus(int knowledgeCount, boolean lexicalReady, boolean vectorReady) { }

    @GetMapping("/retrieve")
    @Operation(summary = "测试 RAG 召回", description = "输入问题，查看召回结果")
    public List<Document> retrieve(@RequestParam @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 2000) String query) {
        return ragKnowledgeService.retrieve(query);
    }
}
