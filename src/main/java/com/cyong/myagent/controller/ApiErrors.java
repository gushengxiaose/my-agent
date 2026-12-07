package com.cyong.myagent.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;

/** Only explicitly public messages may cross the HTTP/SSE boundary. */
public final class ApiErrors {
    private ApiErrors() { }
    public record Failure(int status, String code, String message, String requestId) { }
    public static Failure describe(Throwable error) {
        int status = 500; String code = "INTERNAL_ERROR"; String message = "处理失败，请稍后重试";
        if (error instanceof java.util.concurrent.RejectedExecutionException) {
            status = 429; code = "BUSY"; message = "服务繁忙，请稍后重试";
        } else if (error instanceof com.cyong.myagent.application.DependencyUnavailableException
                || error instanceof org.springframework.dao.DataAccessException) {
            status = 503; code = "DEPENDENCY_UNAVAILABLE"; message = "依赖服务暂不可用，请稍后重试";
            if (error instanceof org.springframework.dao.OptimisticLockingFailureException) {
                status = 409; code = "CONCURRENT_UPDATE"; message = "状态已变化，请刷新后重试";
            }
        } else if (error instanceof java.util.concurrent.CancellationException
                || error instanceof org.springframework.web.context.request.async.AsyncRequestTimeoutException) {
            status = 408; code = "REQUEST_CANCELLED"; message = "请求已取消或超时";
        } else if (error instanceof org.springframework.web.bind.MethodArgumentNotValidException
                || error instanceof jakarta.validation.ConstraintViolationException
                || error instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || error instanceof IllegalArgumentException
                || error instanceof org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
                || error instanceof org.springframework.web.bind.MissingServletRequestParameterException
                || error instanceof org.springframework.web.multipart.support.MissingServletRequestPartException
                || error instanceof org.springframework.web.method.annotation.HandlerMethodValidationException) {
            status = 400; code = "INVALID_INPUT"; message = "输入不合法，请检查必填内容、长度和取值范围";
        } else if (error instanceof org.springframework.web.multipart.MaxUploadSizeExceededException) {
            status = 413; code = "FILE_TOO_LARGE"; message = "附件超过允许大小";
        } else if (error instanceof org.springframework.web.servlet.resource.NoResourceFoundException) {
            status = 404; code = "NOT_FOUND"; message = "请求的内容不存在";
        } else if (error instanceof org.springframework.web.HttpRequestMethodNotSupportedException) {
            status = 405; code = "METHOD_NOT_ALLOWED"; message = "请求方法不支持";
        } else if (error instanceof ResponseStatusException response) {
            status = response.getStatusCode().value(); code = "REQUEST_REJECTED";
            message = status == 404 ? "请求的内容不存在" : "当前状态不允许此操作";
        } else {
            ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(error.getClass(), ResponseStatus.class);
            if (annotation != null) {
                status = annotation.code().value(); code = "REQUEST_REJECTED";
                message = status == 404 ? "请求的内容不存在" : "当前状态不允许此操作，请检查输入或刷新页面";
            }
        }
        return new Failure(status, code, message, UUID.randomUUID().toString());
    }
    public static String publicMessage(Throwable error) { return describe(error).message(); }
}
