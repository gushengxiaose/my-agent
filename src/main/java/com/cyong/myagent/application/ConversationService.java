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

@Service
public class ConversationService {

    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);
    private static final int RECENT_MESSAGE_LIMIT = 20;

    private final ConversationRepository conversationRepository;
    private final RecentConversationMemory recentConversationMemory;
    private final AskQuestionService askQuestionService;
    private final QwenChatService qwenChatService;
    private final GeneratedKnowledgeService generatedKnowledgeService;
    private final Clock clock;

    @Autowired
    public ConversationService(ConversationRepository conversationRepository,
                               RecentConversationMemory recentConversationMemory,
                               AskQuestionService askQuestionService,
                               QwenChatService qwenChatService,
                               GeneratedKnowledgeService generatedKnowledgeService) {
        this(conversationRepository, recentConversationMemory, askQuestionService, qwenChatService,
                generatedKnowledgeService, Clock.systemUTC());
    }

    ConversationService(ConversationRepository conversationRepository,
                        RecentConversationMemory recentConversationMemory,
                        AskQuestionService askQuestionService,
                        QwenChatService qwenChatService,
                        Clock clock) {
        this(conversationRepository, recentConversationMemory, askQuestionService, qwenChatService, null, clock);
    }

    ConversationService(ConversationRepository conversationRepository,
                        RecentConversationMemory recentConversationMemory,
                        AskQuestionService askQuestionService,
                        QwenChatService qwenChatService,
                        GeneratedKnowledgeService generatedKnowledgeService,
                        Clock clock) {
        this.conversationRepository = conversationRepository;
        this.recentConversationMemory = recentConversationMemory;
        this.askQuestionService = askQuestionService;
        this.qwenChatService = qwenChatService;
        this.generatedKnowledgeService = generatedKnowledgeService;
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
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }

        Conversation conversation = findById(conversationId);
        String normalizedMessage = message.trim();
        List<ConversationMessage> history = loadRecentHistory(conversationId);
        ConversationReply reply = generateReply(conversation.mode(), normalizedMessage, history);

        Instant userCreatedAt = clock.instant();
        Instant assistantCreatedAt = userCreatedAt.plusMillis(1);
        ConversationMessage userMessage = new ConversationMessage(
                null, conversationId, "user", normalizedMessage, List.of(), userCreatedAt, false
        );
        ConversationMessage assistantMessage = new ConversationMessage(
                null, conversationId, "assistant", reply.answer(), reply.references(), assistantCreatedAt,
                reply.aiGenerated()
        );

        conversationRepository.appendExchange(conversationId, userMessage, assistantMessage);
        recentConversationMemory.append(conversationId, List.of(userMessage, assistantMessage));
        return reply;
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

    private List<ConversationMessage> loadRecentHistory(String conversationId) {
        List<ConversationMessage> cached = recentConversationMemory.get(conversationId);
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
                                            List<ConversationMessage> history) {
        if (mode == ConversationMode.GENERAL) {
            return new ConversationReply(qwenChatService.chat(message, history), List.of(), true);
        }

        ChatAnswer knowledgeAnswer = askQuestionService.ask(message);
        if (!knowledgeAnswer.references().isEmpty()) {
            return new ConversationReply(knowledgeAnswer.answer(), knowledgeAnswer.references());
        }
        String generatedAnswer = qwenChatService.chat(message, history);
        try {
            generatedKnowledgeService.save(message, generatedAnswer);
        } catch (RuntimeException exception) {
            log.warn("AI 生成内容写入知识库失败，不影响本次回答: {}", exception.getMessage());
        }
        return new ConversationReply(generatedAnswer, List.of(), true);
    }

    private String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            return "新对话";
        }
        return title.trim();
    }
}
