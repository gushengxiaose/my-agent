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
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class InterviewQuestionSelectorTest {

    @Test
    void topicSwitchPrefersAnotherRequestedCategoryOverRagAndDueQuestions() {
        var previous = question("asked", "HashMap", "数组");
        var sameTopic = question("sibling", "HashMap 扩容", "扩容");
        var mysql = new InterviewQuestion("mysql", 1, "mysql", "事务", "MySQL", "中等",
                List.of(), List.of(), "答案", "详细答案");
        var redis = new InterviewQuestion("redis", 1, "redis", "缓存", "Redis", "中等",
                List.of(), List.of(), "答案", "详细答案");
        var repository = mock(QuestionRepository.class);
        var review = mock(InterviewQuestionReviewService.class);
        given(repository.findAll()).willReturn(List.of(previous, sameTopic, mysql, redis));
        given(review.findDueQuestionIds()).willReturn(List.of(sameTopic.id()));
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class),
                mock(InterviewKnowledgeMasteryService.class), review);
        var criteria = new InterviewQuestionSelector.SelectionCriteria("Java 后端", "Java 集合、MySQL",
                "中等", Set.of(previous.id()), List.of(), previous.category());

        assertEquals(mysql.id(), selector.select(criteria, List.of(sameTopic, redis)).id());

        given(repository.findAll()).willReturn(List.of(previous, sameTopic));
        assertEquals(sameTopic.id(), selector.select(criteria, List.of()).id());
    }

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

        InterviewQuestionSelector selector = new InterviewQuestionSelector(repository, rag, masteryService,
                mock(InterviewQuestionReviewService.class));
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

    @Test
    void dueStateStillParticipatesWhenBothQuestionsAreRagCandidates() {
        var fresh = question("fresh", "HashMap 新近复习", "数组");
        var due = question("due", "HashMap 到期复习", "数组");
        var repository = mock(QuestionRepository.class);
        var mastery = mock(InterviewKnowledgeMasteryService.class);
        var review = mock(InterviewQuestionReviewService.class);
        given(repository.findAll()).willReturn(List.of(fresh, due));
        given(review.findDueQuestionIds()).willReturn(List.of(due.id()));
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class), mastery, review);
        var selected = selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(), List.of()), List.of(fresh, due));
        assertEquals(due.id(), selected.id());
    }

    @Test
    void unrelatedDueQuestionDoesNotOverrideRequestedInterviewDirection() {
        var relevant = question("java", "HashMap", "数组");
        var unrelated = new InterviewQuestion("mysql", 1, "mysql", "事务", "MySQL", "中等",
                List.of(), List.of(), "答案", "详细答案");
        var repository = mock(QuestionRepository.class);
        var mastery = mock(InterviewKnowledgeMasteryService.class);
        var review = mock(InterviewQuestionReviewService.class);
        given(repository.findAll()).willReturn(List.of(relevant, unrelated));
        given(review.findDueQuestionIds()).willReturn(List.of(unrelated.id()));
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class), mastery, review);
        assertEquals(relevant.id(), selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(), List.of()), List.of()).id());
    }

    @Test
    void matchingDueQuestionHasPriorityOverRagAndMissingPointScores() {
        var fresh = question("fresh", "HashMap 扩容", "扩容", "数组");
        var due = question("due", "HashMap 到期复习", "数组");
        var repository = mock(QuestionRepository.class);
        var review = mock(InterviewQuestionReviewService.class);
        given(repository.findAll()).willReturn(List.of(fresh, due));
        given(review.findDueQuestionIds()).willReturn(List.of(due.id()));
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class),
                mock(InterviewKnowledgeMasteryService.class), review);
        assertEquals(due.id(), selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(), List.of("扩容")), List.of(fresh)).id());
        assertEquals(fresh.id(), selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(due.id()), List.of()), List.of(fresh)).id());
    }

    @Test
    void persistedPlanDoesNotDependOnLiveDueQueryAndSkipsCompletedIds() {
        var first = question("q1", "HashMap", "数组");
        var second = question("q2", "HashMap 扩容", "扩容");
        var repository = mock(QuestionRepository.class);
        given(repository.findAll()).willReturn(List.of(second, first));
        var review = mock(InterviewQuestionReviewService.class);
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class),
                mock(InterviewKnowledgeMasteryService.class), review);
        assertEquals("q2", selector.selectPlanned(List.of("q1", "q2"), Set.of("q1")).id());
        org.mockito.Mockito.verifyNoInteractions(review);
    }
    @Test
    void fullyMasteredConceptAddsNoWeaknessAndUnseenQuestionIsExplored() {
        var practiced = question("known", "HashMap", "数组");
        var unseen = question("new", "HashMap", "数组");
        var repository = mock(QuestionRepository.class);
        var mastery = mock(InterviewKnowledgeMasteryService.class);
        given(repository.findAll()).willReturn(List.of(practiced, unseen));
        given(mastery.findAll()).willReturn(List.of(new MasterySnapshot("known", "数组", 9,
                BigDecimal.valueOf(100), Instant.now(), List.of(), "MASTERED")));
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class), mastery,
                mock(InterviewQuestionReviewService.class));
        assertEquals("new", selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(), List.of()), List.of()).id());
    }

    @Test
    void duplicateConceptObservationsDoNotAccumulateWeight() {
        var array = question("array", "数组实现", "数组");
        var resize = question("resize", "扩容实现", "扩容");
        var repository = mock(QuestionRepository.class);
        var mastery = mock(InterviewKnowledgeMasteryService.class);
        given(repository.findAll()).willReturn(List.of(array, resize));
        var now = Instant.now();
        var weak = new MasterySnapshot("other", "扩容", 1, BigDecimal.valueOf(10), now, List.of(), "WEAK");
        var moderate = new MasterySnapshot("other2", "数组", 1, BigDecimal.valueOf(60), now, List.of(), "WEAK");
        var observations = new java.util.ArrayList<MasterySnapshot>();
        observations.add(weak);
        for (int i = 0; i < 100; i++) observations.add(moderate);
        given(mastery.findAll()).willReturn(observations);
        var selector = new InterviewQuestionSelector(repository, mock(RagKnowledgeService.class), mastery,
                mock(InterviewQuestionReviewService.class));
        assertEquals("resize", selector.select(new InterviewQuestionSelector.SelectionCriteria(
                "Java", "Java 集合", "中等", Set.of(), List.of()), List.of()).id());
    }
}
