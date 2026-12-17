package dev.vrgovic.lv.api;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns every {@link ApiException} into an RFC 9457 problem detail with code and params. */
@RestControllerAdvice
class ApiExceptionHandler {

  @ExceptionHandler(ApiException.class)
  ProblemDetail handle(ApiException e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(e.code().status(), e.getMessage());
    problem.setTitle(e.code().title());
    problem.setProperty("code", e.code().name());
    problem.setProperty("params", e.params());
    return problem;
  }
}
