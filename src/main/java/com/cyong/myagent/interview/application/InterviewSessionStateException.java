package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewSessionStatus;

public class InterviewSessionStateException extends RuntimeException {

    public InterviewSessionStateException(String sessionId, InterviewSessionStatus status, String action) {
        super("面试会话 " + sessionId + " 当前状态为 " + status + "，不能执行: " + action);
    }
}
