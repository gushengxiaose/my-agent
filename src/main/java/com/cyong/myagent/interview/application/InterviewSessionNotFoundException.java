package com.cyong.myagent.interview.application;

public class InterviewSessionNotFoundException extends RuntimeException {

    public InterviewSessionNotFoundException(String sessionId) {
        super("面试会话不存在: " + sessionId);
    }
}
