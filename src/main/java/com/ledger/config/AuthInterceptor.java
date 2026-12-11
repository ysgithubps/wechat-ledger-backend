package com.ledger.config;

import com.ledger.entity.UserToken;
import com.ledger.repository.UserTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);

    private final UserTokenRepository userTokenRepository;

    public AuthInterceptor(UserTokenRepository userTokenRepository) {
        this.userTokenRepository = userTokenRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String auth = request.getHeader("Authorization");
        String token = null;
        if (auth != null && auth.startsWith("Bearer ")) {
            token = auth.substring(7).trim();
        }
        if (token == null || token.isEmpty()) {
            log.warn("鉴权失败，缺少 token {} {}", request.getMethod(), request.getRequestURI());
            return unauthorized(response);
        }
        UserToken userToken = userTokenRepository.findByToken(token).orElse(null);
        if (userToken == null || userToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("鉴权失败，token 无效或已过期 {} {}", request.getMethod(), request.getRequestURI());
            return unauthorized(response);
        }
        request.setAttribute("userId", userToken.getUserId());
        MDC.put("userId", String.valueOf(userToken.getUserId()));
        log.debug("鉴权通过 userId={} {} {}", userToken.getUserId(), request.getMethod(), request.getRequestURI());
        return true;
    }

    private boolean unauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"未登录或登录已过期\"}");
        return false;
    }
}
