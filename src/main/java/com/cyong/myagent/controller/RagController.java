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

    @GetMapping("/retrieve")
    @Operation(summary = "测试 RAG 召回", description = "输入问题，查看召回结果")
    public List<Document> retrieve(@RequestParam String query) {
        return ragKnowledgeService.retrieve(query);
    }
}
