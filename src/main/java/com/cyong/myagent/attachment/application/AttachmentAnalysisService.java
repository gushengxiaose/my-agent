package com.cyong.myagent.attachment.application;

import com.cyong.myagent.application.AgentRunContext;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.ConversationNotFoundException;
import com.cyong.myagent.application.ConversationRepository;
import com.cyong.myagent.application.GeneratedKnowledgeReview;
import com.cyong.myagent.application.GeneratedKnowledgeService;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import com.cyong.myagent.domain.QuestionReference;
import com.cyong.myagent.application.RecentConversationMemory;
import com.cyong.myagent.domain.ConversationMessage;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.knowledge.MarkdownQuestionParser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Service
public class AttachmentAnalysisService {

    private final AttachmentTextExtractionService extractionService;
    private final AttachmentAiClient aiClient;
    private final AttachmentRecommendationService recommendationService;
    private final GeneratedKnowledgeService generatedKnowledgeService;
    private final AgentRunService agentRunService;
    private final ConversationRepository conversationRepository;
    private final RecentConversationMemory recentConversationMemory;
    private final AttachmentProperties properties;
    private final Clock clock;

    @Autowired
    public AttachmentAnalysisService(AttachmentTextExtractionService extractionService,
                                     AttachmentAiClient aiClient,
                                     AttachmentRecommendationService recommendationService,
                                     GeneratedKnowledgeService generatedKnowledgeService,
                                     AgentRunService agentRunService,
                                     ConversationRepository conversationRepository,
                                     RecentConversationMemory recentConversationMemory,
                                     AttachmentProperties properties) {
        this(extractionService, aiClient, recommendationService, generatedKnowledgeService,
                agentRunService, conversationRepository, recentConversationMemory,
                properties, Clock.systemUTC());
    }

    AttachmentAnalysisService(AttachmentTextExtractionService extractionService,
                              AttachmentAiClient aiClient,
                              AttachmentRecommendationService recommendationService,
                              GeneratedKnowledgeService generatedKnowledgeService,
                              AgentRunService agentRunService,
                              ConversationRepository conversationRepository,
                              RecentConversationMemory recentConversationMemory,
                              AttachmentProperties properties,
                              Clock clock) {
        this.extractionService = extractionService;
        this.aiClient = aiClient;
        this.recommendationService = recommendationService;
        this.generatedKnowledgeService = generatedKnowledgeService;
        this.agentRunService = agentRunService;
        this.conversationRepository = conversationRepository;
        this.recentConversationMemory = recentConversationMemory;
        this.properties = properties;
        this.clock = clock;
    }

    public AttachmentAnalysisResult analyze(MultipartFile file,
                                            String instruction,
                                            String conversationId) {
        return analyze(file, instruction, conversationId, progress -> {
        });
    }

    public AttachmentAnalysisResult analyze(MultipartFile file,
                                            String instruction,
                                            String conversationId,
                                            Consumer<AttachmentProgress> progressListener) {
        Consumer<AttachmentProgress> listener = progressListener == null
                ? progress -> {
                }
                : progressListener;
        if (instruction != null && instruction.length() > 4000) throw new IllegalArgumentException("附件指令不能超过4000字符");
        String normalizedInstruction = instruction == null ? "" : instruction.trim();
        String normalizedConversationId = normalizeConversationId(conversationId);
        if (normalizedConversationId != null
                && conversationRepository.findById(normalizedConversationId).isEmpty()) {
            throw new ConversationNotFoundException(normalizedConversationId);
        }

        String fileName = extractionService.validate(file);
        String userMessage = buildUserMessage(fileName, normalizedInstruction);
        AgentRunContext run = agentRunService.start(
                normalizedConversationId,
                "attachment_analysis",
                userMessage
        );

        try {
            report(listener, "validation", "正在校验附件");
            executeStep(run, "validation", "file_validation", () -> extractionService.validate(file));
            report(listener, "extraction", "正在提取附件内容");
            AttachmentExtractedContent extracted = executeStep(
                    run, "extraction", "text_extraction", () -> extractionService.extract(file));
            report(listener, "classification", "正在识别资料类型和技术点");
            AttachmentContentAnalysis analysis = executeStep(
                    run,
                    "model",
                    "content_classification",
                    () -> aiClient.analyze(normalizedInstruction, extracted.fileName(), extracted.text())
            );
            report(listener, "retrieval", "正在匹配本地面试题");
            List<AttachmentRecommendation> recommendations = executeStep(
                    run,
                    "knowledge",
                    "question_recommendation",
                    () -> recommendationService.recommend(extracted.text(), analysis.knowledgePoints())
            );
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            List<GeneratedKnowledgeReview> imported = analysis.type()
                    == com.cyong.myagent.attachment.domain.AttachmentType.INTERVIEW_KNOWLEDGE
                    ? executeStep(
                    run,
                    "knowledge",
                    "knowledge_candidate_import",
                    () -> {
                        report(listener, "knowledge", "正在整理待审核知识");
                        return importCandidates(extracted, analysis);
                    }
            )
                    : List.of();

            List<String> pendingIds = imported.stream()
                    .filter(item -> item.status() == KnowledgeReviewStatus.PENDING_REVIEW)
                    .map(GeneratedKnowledgeReview::id)
                    .toList();
            List<QuestionReference> references = recommendations.stream()
                    .map(item -> new QuestionReference(item.id(), item.title()))
                    .toList();
            String answer = formatAnswer(analysis, recommendations, pendingIds);
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            if (normalizedConversationId != null) {
                report(listener, "persistence", "正在保存附件分析结果");
                persistExchange(normalizedConversationId, userMessage, answer, references, run.runId());
            }
            agentRunService.recordQualitySignals(run,
                    !recommendations.isEmpty() || !pendingIds.isEmpty(), true);
            agentRunService.succeed(run);

            return new AttachmentAnalysisResult(
                    run.runId(),
                    analysis.type(),
                    extracted.fileName(),
                    preview(extracted.text()),
                    analysis.knowledgePoints(),
                    recommendations,
                    pendingIds,
                    pendingIds.size(),
                    answer,
                    references,
                    true
            );
        } catch (RuntimeException exception) {
            agentRunService.fail(run, "ATTACHMENT_ANALYSIS_FAILED", exception.getClass().getSimpleName());
            throw exception;
        }
    }

    private void report(Consumer<AttachmentProgress> listener, String stage, String message) {
        listener.accept(new AttachmentProgress(stage, message));
    }

    private List<GeneratedKnowledgeReview> importCandidates(AttachmentExtractedContent extracted,
                                                             AttachmentContentAnalysis analysis) {
        String sourceFile = sourceFile(extracted.fileName());
        Map<String, InterviewQuestion> unique = new LinkedHashMap<>();
        parseMarkdownQuestions(extracted.text()).forEach(question -> {
            if (validQuestion(question.title(), question.detailedAnswer())) {
                InterviewQuestion remapped = new InterviewQuestion(
                        question.id(),
                        question.displayOrder(),
                        sourceFile,
                        question.title(),
                        question.category(),
                        question.difficult(),
                        question.tags(),
                        question.keywords(),
                        question.shortAnswer(),
                        question.detailedAnswer(),
                        true
                );
                unique.putIfAbsent(normalizeTitle(remapped.title()), remapped);
            }
        });

        int displayOrder = unique.size() + 1;
        for (AttachmentKnowledgeCandidate candidate : analysis.candidates()) {
            if (unique.size() >= properties.getMaxImportedQuestions()) {
                break;
            }
            if (!validQuestion(candidate.title(), candidate.detailedAnswer())) {
                continue;
            }
            InterviewQuestion question = new InterviewQuestion(
                    "attachment-candidate-" + displayOrder,
                    displayOrder++,
                    sourceFile,
                    candidate.title().trim(),
                    defaultText(candidate.category(), "用户导入"),
                    defaultText(candidate.difficulty(), "待审核"),
                    candidate.tags(),
                    candidate.keywords(),
                    defaultText(candidate.shortAnswer(), candidate.detailedAnswer()),
                    candidate.detailedAnswer().trim(),
                    true
            );
            unique.putIfAbsent(normalizeTitle(question.title()), question);
        }

        return unique.values().stream()
                .limit(properties.getMaxImportedQuestions())
                .map(question -> {
                    if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
                    return generatedKnowledgeService.saveImported(question);
                })
                .toList();
    }

    private List<InterviewQuestion> parseMarkdownQuestions(String text) {
        if (!text.matches("(?sm).*^##\\s+\\d+\\..*")) {
            return List.of();
        }
        try {
            return MarkdownQuestionParser.parse("uploaded.md", text);
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private void persistExchange(String conversationId,
                                 String userContent,
                                 String answer,
                                 List<QuestionReference> references,
                                 String runId) {
        Instant createdAt = clock.instant();
        ConversationMessage userMessage = new ConversationMessage(
                null, conversationId, "user", userContent, List.of(), createdAt, false
        );
        ConversationMessage assistantMessage = new ConversationMessage(
                null,
                conversationId,
                "assistant",
                answer,
                references,
                createdAt.plusMillis(1),
                true,
                runId
        );
        conversationRepository.appendExchange(conversationId, userMessage, assistantMessage);
        recentConversationMemory.append(conversationId, List.of(userMessage, assistantMessage));
    }

    private String formatAnswer(AttachmentContentAnalysis analysis,
                                List<AttachmentRecommendation> recommendations,
                                List<String> pendingIds) {
        StringBuilder answer = new StringBuilder();
        answer.append("## 附件分析结果\n\n")
                .append("**资料类型：** ").append(analysis.type().displayName()).append("\n\n");
        if (!analysis.summary().isBlank()) {
            answer.append(analysis.summary()).append("\n\n");
        }
        if (!analysis.knowledgePoints().isEmpty()) {
            answer.append("**识别到的技术点：** ")
                    .append(String.join("、", analysis.knowledgePoints()))
                    .append("\n\n");
        }
        if (!recommendations.isEmpty()) {
            answer.append("### 推荐面试题\n\n");
            for (int index = 0; index < recommendations.size(); index++) {
                AttachmentRecommendation recommendation = recommendations.get(index);
                answer.append(index + 1).append(". ").append(recommendation.title());
                if (!recommendation.matchedKnowledgePoints().isEmpty()) {
                    answer.append("（匹配：")
                            .append(String.join("、", recommendation.matchedKnowledgePoints()))
                            .append("）");
                }
                answer.append("\n");
            }
            answer.append("\n以上题目均来自当前已发布题库，可用于后续模拟面试。\n\n");
        } else if (analysis.type() != com.cyong.myagent.attachment.domain.AttachmentType.INTERVIEW_KNOWLEDGE) {
            answer.append("当前题库中没有找到与该资料明确匹配的题目。\n\n");
        }

        if (analysis.type() == com.cyong.myagent.attachment.domain.AttachmentType.INTERVIEW_KNOWLEDGE) {
            if (pendingIds.isEmpty()) {
                answer.append("没有识别到同时包含明确题目和答案的新条目，因此未写入知识库。");
            } else {
                answer.append("### 待审核知识\n\n已生成 ")
                        .append(pendingIds.size())
                        .append(" 条待审核知识。它们当前不会参与 RAG 检索，请在知识审核接口中确认后再发布。\n\n")
                        .append("候选 ID：`")
                        .append(String.join("`、`", pendingIds))
                        .append("`");
            }
        }
        return answer.toString().trim();
    }

    private String normalizeConversationId(String conversationId) {
        return conversationId == null || conversationId.isBlank() ? null : conversationId.trim();
    }

    private String buildUserMessage(String fileName, String instruction) {
        String attachment = "[附件：" + fileName + "]";
        return instruction.isBlank() ? attachment : attachment + "\n" + instruction;
    }

    private String preview(String text) {
        return text.length() <= 1_500 ? text : text.substring(0, 1_500) + "...";
    }

    private boolean validQuestion(String title, String answer) {
        return title != null && title.trim().length() >= 3
                && answer != null && answer.trim().length() >= 5;
    }

    private String sourceFile(String fileName) {
        String value = "user-upload/" + fileName;
        return value.length() <= 190 ? value : value.substring(0, 190);
    }

    private String normalizeTitle(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "").trim();
    }

    private String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback.trim() : value.trim();
    }

    private <T> T executeStep(AgentRunContext run,
                              String type,
                              String name,
                              Supplier<T> action) {
        return agentRunService.executeStep(run, type, name, action);
    }
}
