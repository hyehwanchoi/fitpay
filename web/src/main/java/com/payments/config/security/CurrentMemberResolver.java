package com.payments.config.security;

import com.payments.common.BusinessException;
import com.payments.common.CurrentMember;
import com.payments.common.ErrorCode;
import com.payments.common.MemberPrincipal;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class CurrentMemberResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentMember.class);
    }

    @Override
    public MemberPrincipal resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer container,
            NativeWebRequest request,
            WebDataBinderFactory factory) {
        if (SecurityContextHolder.getContext().getAuthentication()
                instanceof JwtAuthenticationToken token) {
            return new MemberPrincipal(
                    Long.parseLong(token.getToken().getSubject()),
                    token.getToken().getClaimAsString("role"),
                    token.getToken().getId(),
                    token.getToken().getExpiresAt());
        }
        throw new BusinessException(ErrorCode.AUTH_UNAUTHORIZED);
    }
}
