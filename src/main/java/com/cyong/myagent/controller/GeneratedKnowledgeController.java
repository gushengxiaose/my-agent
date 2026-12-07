package com.cyong.myagent.controller;

import com.cyong.myagent.application.GeneratedKnowledgeReview;
import com.cyong.myagent.application.GeneratedKnowledgeService;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge/generated")
@Tag(name = "AI 生成知识审核", description = "审核 AI 生成的候选面试题，审核通过后才进入默认 RAG 检索")
public class GeneratedKnowledgeController {

    private final GeneratedKnowledgeService generatedKnowledgeService;

    public GeneratedKnowledgeController(GeneratedKnowledgeService generatedKnowledgeService) {
        this.generatedKnowledgeService = generatedKnowledgeService;
    }

    @GetMapping("/pending")
    @Operation(summary = "查询待审核知识")
    public List<GeneratedKnowledgeReview> pending() {
        return generatedKnowledgeService.findByStatus(KnowledgeReviewStatus.PENDING_REVIEW);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查看审核与异步发布状态")
    public GeneratedKnowledgeReview detail(@PathVariable String id) {
        return generatedKnowledgeService.findById(id);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "审核通过并加入可重试发布队列")
    public GeneratedKnowledgeReview approve(@PathVariable String id,
                                            @Valid @RequestBody ReviewRequest request) {
        return generatedKnowledgeService.approve(id, request.reviewer());
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "拒绝 AI 生成知识")
    public GeneratedKnowledgeReview reject(@PathVariable String id,
                                           @Valid @RequestBody ReviewRequest request) {
        return generatedKnowledgeService.reject(id, request.reviewer());
    }

    public record ReviewRequest(@NotBlank @jakarta.validation.constraints.Size(max = 120) String reviewer) {
    }
}
