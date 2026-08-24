package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.ConversationRepository;
import com.cyong.myagent.application.QuestionReference;
import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;
import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class MySqlConversationRepositoryTest {

    private static final String CONVERSATION_ID = "persistence-test";
    private static final Instant START = Instant.parse("2026-08-18T04:00:00Z");

    @Autowired
    private ConversationRepository conversationRepository;

    @BeforeEach
    void cleanDatabase() {
        conversationRepository.deleteAll();
    }

    @Test
    void shouldPersistReadRecentAndDeleteConversationMessages() {
        Conversation conversation = new Conversation(
                CONVERSATION_ID,
                "持久化测试",
                ConversationMode.GENERAL,
                START,
                START
        );
        conversationRepository.save(conversation);

        for (int index = 0; index < 3; index++) {
            Instant userTime = START.plusSeconds(index * 2L);
            conversationRepository.appendExchange(
                    CONVERSATION_ID,
                    message(null, "user", "问题 " + index, userTime, List.of()),
                    index == 2
                            ? new ConversationMessage(
                            null, CONVERSATION_ID, "assistant", "回答 " + index,
                            List.of(new QuestionReference(2L, "线程池")),
                            userTime.plusSeconds(1), false, "run-persistence-test")
                            : message(null, "assistant", "回答 " + index, userTime.plusSeconds(1), List.of())
            );
        }

        List<ConversationMessage> allMessages = conversationRepository.findMessages(CONVERSATION_ID);
        List<ConversationMessage> recentMessages = conversationRepository.findRecentMessages(CONVERSATION_ID, 2);

        assertEquals(6, allMessages.size());
        assertEquals("问题 0", allMessages.get(0).content());
        assertEquals(2, recentMessages.size());
        assertEquals("回答 2", recentMessages.get(1).content());
        assertEquals(1, allMessages.get(5).references().size());
        assertEquals("run-persistence-test", allMessages.get(5).runId());
        assertTrue(conversationRepository.findById(CONVERSATION_ID).isPresent());

        conversationRepository.deleteById(CONVERSATION_ID);

        assertTrue(conversationRepository.findById(CONVERSATION_ID).isEmpty());
        assertTrue(conversationRepository.findMessages(CONVERSATION_ID).isEmpty());
    }

    private ConversationMessage message(Long id,
                                        String role,
                                        String content,
                                        Instant createdAt,
                                        List<QuestionReference> references) {
        return new ConversationMessage(id, CONVERSATION_ID, role, content, references, createdAt);
    }
}
