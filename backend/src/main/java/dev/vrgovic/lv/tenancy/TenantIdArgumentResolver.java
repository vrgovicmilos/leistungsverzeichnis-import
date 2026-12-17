package dev.vrgovic.lv.tenancy;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Supplies a {@link TenantId} to controller parameters from the {@code X-Tenant-Id} header. A
 * missing header means {@link TenantId#DEFAULT}; any other non-positive or non-numeric value is
 * rejected. The tenant is never taken from request bodies or uploaded files.
 */
class TenantIdArgumentResolver implements HandlerMethodArgumentResolver {

  static final String HEADER = "X-Tenant-Id";

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return TenantId.class.equals(parameter.getParameterType());
  }

  @Override
  public TenantId resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer mavContainer,
      NativeWebRequest webRequest,
      WebDataBinderFactory binderFactory) {
    return resolve(webRequest.getHeader(HEADER));
  }

  static TenantId resolve(String headerValue) {
    if (headerValue == null) {
      return TenantId.DEFAULT;
    }
    long value;
    try {
      value = Long.parseLong(headerValue);
    } catch (NumberFormatException e) {
      throw new InvalidTenantIdException(headerValue);
    }
    if (value <= 0) {
      throw new InvalidTenantIdException(headerValue);
    }
    return new TenantId(value);
  }
}
