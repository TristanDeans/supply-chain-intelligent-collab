package org.td.basic.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.td.util.AjaxResult;

/**
 * 文件上传异常统一返回 AjaxResult，避免超限时返回空 413 / 断开连接导致前端只提示“网络请求失败”。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String UPLOAD_LIMIT_MESSAGE =
            "附件超过上传限制：单个附件不能超过 10MB，最多 10 个附件且合计不能超过 40MB";

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<AjaxResult<Void>> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("上传附件超过限制：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(AjaxResult.error(HttpStatus.PAYLOAD_TOO_LARGE.value(), UPLOAD_LIMIT_MESSAGE));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<AjaxResult<Void>> handleMultipart(MultipartException e) {
        log.warn("multipart 请求解析失败：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(AjaxResult.error(HttpStatus.BAD_REQUEST.value(), "附件上传失败，请重新选择文件后再试"));
    }

    /** JSON 请求体字段类型不匹配时返回可读提示，不把 Jackson 英文堆栈抛给页面。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<AjaxResult<Void>> handleUnreadableBody(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败：{}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(AjaxResult.error(HttpStatus.BAD_REQUEST.value(), "提交的数据格式有误，请检查数字、金额、日期等字段"));
    }
}
