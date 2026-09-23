package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;

public record InterviewReviewCard(
        InterviewQuestion question,
        QuestionReviewSnapshot review,
        long overdueDays
) {
}
