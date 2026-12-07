package com.cyong.myagent.application;

import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;
import com.cyong.myagent.domain.ConversationMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@Service
public class ConversationService {

    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);
    private static final int RECENT_MESSAGE_LIMIT = 20;

    private final ConversationRepository conversationRepository;
    private final RecentConversationMemory recentConversationMemory;
    private final AskQuestionService askQuestionService;
    private final QwenChatService qwenChatService;
    private final GeneratedKnowledgeService generatedKnowledgeService;
    private final AgentToolRegistry agentToolRegistry;
    private final AgentRouter agentRouter;
    private final AgentRunService agentRunService;
    private final AgentRunContextHolder agentRunContextHolder;
    private final Clock clock;

    @Autowired
    public ConversationService(ConversationRepository conversationRepository,
                               RecentConversationMemory recentConversationMemory,
                               AskQuestionService askQuestionService,
                               QwenChatService qwenChatService,
                               GeneratedKnowledgeService generatedKnowledgeService,
                               AgentToolRegistry agentToolRegistry,
                               AgentRunService agentRunService,
                               AgentRouter agentRouter,
                               AgentRunContextHolder agentRunContextHolder) {
        this(conversationRepository, recentConversationMemory, askQuestionService, qwenChatService,
                generatedKnowledgeService, agentToolRegistry, agentRunService, agentRouter,
                agentRunContextHolder, Clock.systemUTC());
    }

    ConversationService(ConversationRepository conversationRepository,
                        RecentConversationMemory recentConversationMemory,
                        AskQuestionService askQuestionService,
                        QwenChatService qwenChatService,
                        Clock clock) {
        this(conversationRepository, recentConversationMemory, askQuestionService, qwenChatService,
                null, null, null, null, null, clock);
    }

    ConversationService(ConversationRepository conversationRepository,
                        RecentConversationMemory recentConversationMemory,
                        AskQuestionService askQuestionService,
                        QwenChatService qwenChatService,
                        GeneratedKnowledgeService generatedKnowledgeService,
                        Clock clock) {
        this(conversationRepository, recentConversationMemory, askQuestionService, qwenChatService,
                generatedKnowledgeService, null, null, null, null, clock);
    }

    ConversationService(ConversationRepository conversationRepository,
                        RecentConversationMemory recentConversationMemory,
                        AskQuestionService askQuestionService,
                        QwenChatService qwenChatService,
                        GeneratedKnowledgeService generatedKnowledgeService,
                        AgentToolRegistry agentToolRegistry,
                        AgentRunService agentRunService,
                        AgentRouter agentRouter,
                        AgentRunContextHolder agentRunContextHolder,
                        Clock clock) {
        this.conversationRepository = conversationRepository;
        this.recentConversationMemory = recentConversationMemory;
        this.askQuestionService = askQuestionService;
        this.qwenChatService = qwenChatService;
        this.generatedKnowledgeService = generatedKnowledgeService;
        this.agentToolRegistry = agentToolRegistry;
        this.agentRouter = agentRouter;
        this.agentRunService = agentRunService;
        this.agentRunContextHolder = agentRunContextHolder;
        this.clock = clock;
    }

    public Conversation create(String modeValue) {
        return create(modeValue, "新对话");
    }

    public Conversation create(String modeValue, String title) {
        ConversationMode mode = ConversationMode.fromValue(modeValue);
        Instant now = clock.instant();
        Conversation conversation = new Conversation(
                UUID.randomUUID().toString(),
                normalizeTitle(title),
                mode,
                now,
                now
        );
        return conversationRepository.save(conversation);
    }

    public List<Conversation> findAll() {
        return conversationRepository.findAll();
    }

    public Conversation findById(String conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    public List<ConversationMessage> findMessages(String conversationId) {
        findById(conversationId);
        return conversationRepository.findMessages(conversationId);
    }

    public ConversationReply chat(String conversationId, String message) {
        return chat(conversationId, message, progress -> {
        });
    }

    public ConversationReply chat(String conversationId,
                                   String message,
                                   Consumer<ConversationProgress> progressListener) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }

        Consumer<ConversationProgress> listener = progressListener == null
                ? progress -> {
                }
                : progressListener;
        report(listener, "understanding", "正在理解你的问题");
        Conversation conversation = findById(conversationId);
        InputLimits.text(message, "message", 2000);
        String normalizedMessage = message.trim();
        List<ConversationMessage> history = loadRecentHistory(conversationId, conversation.updatedAt());
        report(listener, "routing", "正在判断回答路径");
        AgentRunContext run = agentRunService == null
                ? null
                : agentRunService.start(conversationId, conversation.mode().value(), normalizedMessage);

        ConversationReply reply;
        try {
            reply = agentRunContextHolder == null
                    ? generateReply(conversation.mode(), normalizedMessage, history, run, listener)
                    : agentRunContextHolder.execute(run,
                    () -> generateReply(conversation.mode(), normalizedMessage, history, run, listener));
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            report(listener, "persistence", "正在保存会话记录");
            Instant userCreatedAt = clock.instant();
            Instant assistantCreatedAt = userCreatedAt.plusMillis(1);
            ConversationMessage userMessage = new ConversationMessage(
                    null, conversationId, "user", normalizedMessage, List.of(), userCreatedAt, false
            );
            ConversationMessage assistantMessage = new ConversationMessage(
                    null, conversationId, "assistant", reply.answer(), reply.references(), assistantCreatedAt,
                    reply.aiGenerated(), run == null ? null : run.runId()
            );

            conversationRepository.appendExchange(conversationId, userMessage, assistantMessage);
            recentConversationMemory.append(conversationId, List.of(userMessage, assistantMessage), conversation.updatedAt());
            if (agentRunService != null) {
                agentRunService.recordQualitySignals(run, !reply.references().isEmpty(), reply.aiGenerated());
                agentRunService.succeed(run);
            }
        } catch (RuntimeException exception) {
            if (agentRunService != null) agentRunService.fail(run, "AGENT_EXECUTION_FAILED", exception.getClass().getSimpleName());
            throw exception;
        }
        return new ConversationReply(run == null ? null : run.runId(),
                reply.answer(), reply.references(), reply.aiGenerated());
    }

    public void delete(String conversationId) {
        findById(conversationId);
        conversationRepository.deleteById(conversationId);
        recentConversationMemory.delete(conversationId);
    }

    public void deleteAll() {
        List<String> conversationIds = conversationRepository.findAll().stream()
                .map(Conversation::id)
                .toList();
        conversationRepository.deleteAll();
        conversationIds.forEach(recentConversationMemory::delete);
    }

    private List<ConversationMessage> loadRecentHistory(String conversationId, Instant committedAt) {
        List<ConversationMessage> cached = recentConversationMemory.get(conversationId, committedAt);
        if (!cached.isEmpty()) {
            return cached;
        }

        List<ConversationMessage> stored = conversationRepository.findRecentMessages(
                conversationId,
                RECENT_MESSAGE_LIMIT
        );
        if (!stored.isEmpty()) {
            recentConversationMemory.replace(conversationId, stored);
        }
        return stored;
    }

    private ConversationReply generateReply(ConversationMode mode,
                                            String message,
                                            List<ConversationMessage> history,
                                            AgentRunContext run,
                                            Consumer<ConversationProgress> progressListener) {
        if (mode == ConversationMode.GENERAL) {
            ConversationReply routedReply = tryToolRoute(mode, message, run, progressListener);
            if (routedReply != null) {
                if (routedReply.aiGenerated() && routedReply.references().isEmpty()) {
                    report(progressListener, "generation", "正在调用模型生成回答");
                    String answer = executeStep(run, "model", "qwen_chat",
                            () -> qwenChatService.chat(message, history));
                    return new ConversationReply(answer, List.of(), true);
                }
                return routedReply;
            }
            report(progressListener, "generation", "正在调用模型生成回答");
            String answer = executeStep(run, "model", "qwen_chat",
                    () -> qwenChatService.chat(message, history));
            return new ConversationReply(answer, List.of(), true);
        }

        ConversationReply routedReply = tryToolRoute(mode, message, run, progressListener);
        if (routedReply != null && routedReply.references().isEmpty()
                && routedReply.aiGenerated()) {
            return fallbackToQwen(message, history, run, progressListener);
        }
        if (routedReply != null) {
            return routedReply;
        }

        ChatAnswer knowledgeAnswer;
        if (agentToolRegistry == null) {
            report(progressListener, "retrieval", "正在检索本地题库");
            knowledgeAnswer = executeStep(run, "tool", "interview_question",
                    () -> askQuestionService.ask(message));
        } else {
            report(progressListener, "retrieval", "正在检索本地题库");
            AgentToolResult toolResult = executeStep(run, "tool", "interview_question",
                    () -> agentToolRegistry.execute("interview_question", new AgentToolRequest(message)));
            if (!toolResult.success() || !(toolResult.data() instanceof ChatAnswer answer)) {
                throw new IllegalStateException(toolResult.message());
            }
            knowledgeAnswer = answer;
        }
        if (!knowledgeAnswer.references().isEmpty()) {
            return new ConversationReply(knowledgeAnswer.answer(), knowledgeAnswer.references());
        }
        return fallbackToQwen(message, history, run, progressListener);
    }

    private ConversationReply tryToolRoute(ConversationMode mode,
                                            String message,
                                           AgentRunContext run,
                                           Consumer<ConversationProgress> progressListener) {
        if (agentRouter == null) {
            return null;
        }

        AgentRoute route = agentRouter.route(message, mode);
        if (!route.handled()) {
            return null;
        }

        String progressMessage = switch (route.toolName()) {
            case "interview_question" -> "正在检索本地题库";
            case "weather_query" -> "正在查询天气服务";
            case "time_query" -> "正在查询当前时间";
            default -> "正在调用相关工具";
        };
        report(progressListener, "tool", progressMessage);
        AgentToolResult result = executeStep(run, "tool", route.toolName(),
                () -> agentRouter.execute(route, new AgentToolRequest(message)));
        if (!result.success()) {
            throw new IllegalStateException(result.message());
        }
        if (result.data() instanceof ChatAnswer answer) {
            if (!answer.references().isEmpty()) {
                return new ConversationReply(answer.answer(), answer.references());
            }
            return new ConversationReply(answer.answer(), List.of(), true);
        }
        return new ConversationReply(String.valueOf(result.data()), List.of());
    }

    private ConversationReply fallbackToQwen(String message,
                                              List<ConversationMessage> history,
                                              AgentRunContext run,
                                              Consumer<ConversationProgress> progressListener) {
        report(progressListener, "generation", "本地题库未命中，正在调用 AI 生成回答");
        String generatedAnswer = executeStep(run, "model", "qwen_chat_fallback",
                () -> qwenChatService.chat(message, history));
        if (generatedKnowledgeService != null) {
            try {
                report(progressListener, "persistence", "正在整理并保存本次生成内容");
                executeStep(run, "knowledge", "save_ai_generated_knowledge",
                        () -> generatedKnowledgeService.save(message, generatedAnswer));
            } catch (RuntimeException exception) {
                log.warn("AI 生成内容写入知识库失败，不影响本次回答: {}", exception.getMessage());
            }
        }
        return new ConversationReply(generatedAnswer, List.of(), true);
    }

    private void report(Consumer<ConversationProgress> listener, String stage, String message) {
        if (listener != null) {
            listener.accept(new ConversationProgress(stage, message));
        }
    }

    private <T> T executeStep(AgentRunContext run,
                              String type,
                              String name,
                              java.util.function.Supplier<T> action) {
        if (agentRunService == null) {
            return action.get();
        }
        return agentRunService.executeStep(run, type, name, action);
    }

    private String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            return "新对话";
        }
        return title.trim();
    }
}
