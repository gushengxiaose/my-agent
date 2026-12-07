package com.cyong.myagent.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrors.Failure> handle(Exception exception) {
        var failure = ApiErrors.describe(exception);
        log.warn("Request failed: requestId={}, code={}, exception={}", failure.requestId(), failure.code(), exception.getClass().getSimpleName());
        return ResponseEntity.status(failure.status()).body(failure);
    }
}
