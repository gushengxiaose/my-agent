package com.cyong.myagent.controller;

import com.cyong.myagent.interview.application.InterviewQuestionReviewService;
import com.cyong.myagent.interview.application.InterviewReviewCard;
import com.cyong.myagent.interview.application.QuestionReviewSnapshot;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/interview/reviews")
public class InterviewReviewController {
    private final InterviewQuestionReviewService service;

    public InterviewReviewController(InterviewQuestionReviewService service) {
        this.service = service;
    }

    @GetMapping("/due")
    public List<InterviewReviewCard> due() {
        return service.findDueQuestions();
    }

    @GetMapping("/states")
    public List<QuestionReviewSnapshot> states() {
        return service.findAll();
    }
}
