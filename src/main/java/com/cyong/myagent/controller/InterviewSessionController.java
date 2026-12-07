package com.cyong.myagent.controller;

import com.cyong.myagent.controller.dto.CreateInterviewSessionRequest;
import com.cyong.myagent.controller.dto.SubmitInterviewAnswerRequest;
import com.cyong.myagent.interview.application.InterviewReport;
import com.cyong.myagent.interview.application.InterviewSessionService;
import com.cyong.myagent.interview.application.InterviewSessionView;
import com.cyong.myagent.interview.application.InterviewTurnView;
import com.cyong.myagent.interview.application.QuestionReviewSnapshot;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/interview/sessions")
@Tag(name = "Java 面试训练", description = "有状态的 Java 面试、答题评价、自适应追问和面试报告")
public class InterviewSessionController {

    private final InterviewSessionService interviewSessionService;

    public InterviewSessionController(InterviewSessionService interviewSessionService) {
        this.interviewSessionService = interviewSessionService;
    }

    @GetMapping
    @Operation(summary = "查询面试历史")
    public List<InterviewSessionView> findAll(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size) {
        return interviewSessionService.findAll(page, size);
    }

    @PostMapping
    @Operation(summary = "创建正式面试", description = "选择目标岗位、方向、难度和题目数量后立即返回第一道题")
    public InterviewSessionView create(@Valid @RequestBody CreateInterviewSessionRequest request) {
        if (request.resumeContext() != null && !request.resumeContext().isBlank()) {
            return interviewSessionService.create(request.targetRole(), request.direction(),
                    request.difficulty(), request.totalQuestions(), request.resumeContext());
        }
        return interviewSessionService.create(request.targetRole(), request.direction(),
                request.difficulty(), request.totalQuestions());
    }

    @GetMapping("/{sessionId}")
    @Operation(summary = "查询面试当前状态和题目")
    public InterviewSessionView findById(@PathVariable String sessionId) {
        return interviewSessionService.findById(sessionId);
    }

    @PostMapping("/review")
    @Operation(summary = "创建今日复习", description = "仅从当前到期题目组卷，并保存本次题单")
    public InterviewSessionView createReview(@Valid @RequestBody ReviewRequest request) {
        return interviewSessionService.createReview(request.limit());
    }

    public record ReviewRequest(@Min(1) @Max(20) int limit) { }

    @PostMapping("/{sessionId}/answer")
    @Operation(summary = "提交当前题目回答")
    public AnswerResponse answer(@PathVariable String sessionId,
                                        @Valid @RequestBody SubmitInterviewAnswerRequest request) {
        var result = interviewSessionService.submitAnswer(sessionId, request.answer());
        boolean showFeedback = "DAILY_REVIEW".equals(result.session().trainingMode());
        return new AnswerResponse(result.session(), showFeedback ? result.turn() : null,
                showFeedback ? result.evaluation() : null, result.completed(), result.canContinue(),
                result.runId(), showFeedback ? result.review() : null,
                !result.evaluation().updatesLearningState());
    }

    public record AnswerResponse(InterviewSessionView session, InterviewTurnView turn,
                                 InterviewEvaluation evaluation, boolean completed, boolean canContinue,
                                 String runId, QuestionReviewSnapshot review, boolean retryRequired) { }

    @PostMapping("/{sessionId}/next")
    @Operation(summary = "继续下一题或开始追问")
    public InterviewSessionView next(@PathVariable String sessionId) {
        return interviewSessionService.next(sessionId);
    }

    @PostMapping("/{sessionId}/finish")
    @Operation(summary = "结束面试并生成报告")
    public InterviewSessionView finish(@PathVariable String sessionId) {
        return interviewSessionService.finish(sessionId);
    }

    @GetMapping("/{sessionId}/report")
    @Operation(summary = "查询面试总结报告")
    public InterviewReport report(@PathVariable String sessionId) {
        return interviewSessionService.report(sessionId);
    }
}
