package com.cyong.myagent.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidReviewerException extends RuntimeException {

    public InvalidReviewerException() {
        super("reviewer 不能为空");
    }
}
