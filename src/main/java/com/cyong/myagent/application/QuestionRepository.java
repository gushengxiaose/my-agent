package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;

import java.util.List;

public interface QuestionRepository {
    List<InterviewQuestion> findAll();
}
