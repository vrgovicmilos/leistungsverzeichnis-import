package dev.vrgovic.lv.api;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/**
 * Turns every {@link ApiException}, and the framework errors a client can cause, into an RFC 9457
 * problem detail with code and params.
 */
@RestControllerAdvice
class ApiExceptionHandler {

  private final DataSize maxFileSize;

  ApiExceptionHandler(@Value("${spring.servlet.multipart.max-file-size}") DataSize maxFileSize) {
    this.maxFileSize = maxFileSize;
  }

  @ExceptionHandler(ApiException.class)
  ProblemDetail handle(ApiException e) {
    return problem(e.code(), e.getMessage(), e.params());
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  ProblemDetail handle(MethodArgumentTypeMismatchException e) {
    return handle(new RequestInvalidException(e.getName(), String.valueOf(e.getValue())));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ProblemDetail handle(HttpMessageNotReadableException e) {
    return handle(new RequestInvalidException("body", null));
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ProblemDetail handle(MaxUploadSizeExceededException e) {
    return problem(
        ErrorCode.FILE_TOO_LARGE,
        "Uploaded file exceeds " + maxFileSize.toBytes() + " bytes",
        Map.of("maxBytes", maxFileSize.toBytes()));
  }

  /** A request that is not a readable multipart upload has no file to import. */
  @ExceptionHandler(MultipartException.class)
  ProblemDetail handle(MultipartException e) {
    return problem(ErrorCode.FILE_REQUIRED, "Request is not a readable multipart upload", Map.of());
  }

  private static ProblemDetail problem(ErrorCode code, String detail, Map<String, Object> params) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
    problem.setTitle(code.title());
    problem.setProperty("code", code.name());
    problem.setProperty("params", params);
    return problem;
  }
}
