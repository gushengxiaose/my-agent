package com.cyong.myagent.attachment.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class AttachmentProcessingException extends RuntimeException {

    public AttachmentProcessingException(String message) {
        super(message);
    }

    public AttachmentProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
