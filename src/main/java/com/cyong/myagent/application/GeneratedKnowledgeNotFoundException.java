package com.cyong.myagent.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class GeneratedKnowledgeNotFoundException extends RuntimeException {

    public GeneratedKnowledgeNotFoundException(String id) {
        super("AI 生成知识不存在: " + id);
    }
}
