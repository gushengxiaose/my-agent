package com.cyong.myagent.controller;

import com.cyong.myagent.application.QuestionSearchService;
import com.cyong.myagent.domain.InterviewQuestion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
@Tag(name = "Java 高频题库", description = "查询本地 Java 高频面试题")
public class QuestionController {
    private final QuestionSearchService questionSearchService;

    public QuestionController(QuestionSearchService questionSearchService) {
        this.questionSearchService = questionSearchService;
    }

    @GetMapping
    @Operation(summary = "搜索面试题", description = "根据关键词搜索本地 Java 高频面试题，keyword 为空时返回全部题目")
    public List<InterviewQuestion> search(@RequestParam(required = false, defaultValue = "") String keyword) {
        return questionSearchService.search(keyword);
    }

    @GetMapping("/{id}")
    @Operation(summary = "根据知识库 ID 查询面试题", description = "根据文件名和题号组成的知识库 ID 查询单个 Java 高频面试题")
    public ResponseEntity<InterviewQuestion> findById(@PathVariable String id) {
        return questionSearchService.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
