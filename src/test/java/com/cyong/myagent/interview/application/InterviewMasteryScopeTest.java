package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.*;
import com.cyong.myagent.interview.domain.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InterviewMasteryScopeTest {
    @Test void followUpOnlyUpdatesObservedPointsAndFallbackDoesNotUpdateAnything() {
        var repository = mock(InterviewKnowledgeMasteryJpaRepository.class);
        var mapper = new ObjectMapper();
        var service = new InterviewKnowledgeMasteryService(repository, mapper, new InterviewJsonCodec(mapper), mock(InterviewQuestionReviewService.class));
        var question = new InterviewQuestion(1, "HashMap", "Java", "中等", List.of(), List.of("数组", "红黑树", "扩容"), "数组红黑树扩容", "详细答案");
        var evaluation = new InterviewEvaluation(90,90,90,90,90,List.of("红黑树"),List.of(),List.of(),List.of(),false,"",List.of("1"));
        service.record(question, "请解释红黑树", evaluation, Instant.now());
        var argument = org.mockito.ArgumentCaptor.forClass(InterviewKnowledgeMasteryEntity.class);
        verify(repository).save(argument.capture());
        assertEquals("红黑树", argument.getValue().getKnowledgePoint());
        assertEquals(1, argument.getValue().getAttemptCount());
        clearInvocations(repository);
        service.record(question, question.title(), evaluation.withSource(EvaluationSource.FALLBACK, "INVALID_MODEL_OUTPUT"), Instant.now());
        verifyNoInteractions(repository);
    }
}
