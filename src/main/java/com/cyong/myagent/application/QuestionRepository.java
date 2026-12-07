package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;

import java.util.List;

public interface QuestionRepository {
    List<InterviewQuestion> findAll();
    default java.util.Optional<InterviewQuestion> findById(String id) {
        return findAll().stream().filter(question -> question.id().equals(id)).findFirst();
    }
}
