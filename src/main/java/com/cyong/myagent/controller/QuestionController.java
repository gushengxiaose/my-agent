package com.cyong.myagent.controller;

import com.cyong.myagent.application.QuestionSearchService;
import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
    private final QuestionSearchService questionSearchService;

    public QuestionController(QuestionSearchService questionSearchService) {
        this.questionSearchService = questionSearchService;
    }

    @GetMapping
    public List<InterviewQuestion> search(@RequestParam(required = false, defaultValue = "") String keyword) {
        return questionSearchService.search(keyword);
    }

    @GetMapping("/{id}")
    public ResponseEntity<InterviewQuestion> findById(@PathVariable Long id) {
        return questionSearchService.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
