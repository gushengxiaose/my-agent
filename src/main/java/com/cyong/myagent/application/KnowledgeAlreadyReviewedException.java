package com.cyong.myagent.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class KnowledgeAlreadyReviewedException extends RuntimeException {

    public KnowledgeAlreadyReviewedException(KnowledgeReviewStatus status) {
        super("知识已完成审核，当前状态: " + status);
    }
}
