package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.application.RagKnowledgeService;
import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class InterviewQuestionSelectorTest {

    @Test
    void shouldPreferSiblingQuestionForAWeakKnowledgePoint() {
        InterviewQuestion first = question("java-collection-1", "HashMap 基础", "数组");
        InterviewQuestion sibling = question("java-collection-2", "HashMap 扩容", "数组", "扩容");
        QuestionRepository repository = mock(QuestionRepository.class);
        RagKnowledgeService rag = mock(RagKnowledgeService.class);
        InterviewKnowledgeMasteryService masteryService = mock(InterviewKnowledgeMasteryService.class);
        given(repository.findAll()).willReturn(List.of(first, sibling));
        given(masteryService.findAll()).willReturn(List.of(new MasterySnapshot(
                first.id(), "扩容", 1, BigDecimal.valueOf(20),
                Instant.parse("2026-08-25T00:00:00Z"), List.of("MISSING_KNOWLEDGE"), "WEAK")));

        InterviewQuestionSelector selector = new InterviewQuestionSelector(repository, rag, masteryService);
        InterviewQuestion selected = selector.select(
                new InterviewQuestionSelector.SelectionCriteria(
                        "Java 后端", "Java 集合", "中等", Set.of(first.id()), List.of()),
                List.of()
        );

        assertEquals(sibling.id(), selected.id());
    }

    private InterviewQuestion question(String id, String title, String... keywords) {
        return new InterviewQuestion(id, 1, "java-collection", title, "Java 集合", "中等",
                List.of("HashMap"), List.of(keywords), "短答案", "详细答案");
    }
}
