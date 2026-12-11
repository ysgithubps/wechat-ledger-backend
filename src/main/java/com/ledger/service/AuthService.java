package com.ledger.service;

import com.ledger.dto.LedgerDtos.LoginRequestDto;
import com.ledger.dto.LedgerDtos.LoginResultDto;
import com.ledger.dto.LedgerDtos.UserDto;
import com.ledger.entity.AppUser;
import com.ledger.entity.UserToken;
import com.ledger.repository.AppUserRepository;
import com.ledger.repository.UserTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final long TOKEN_DAYS = 30;

    private final AppUserRepository appUserRepository;
    private final UserTokenRepository userTokenRepository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final WorkspaceService workspaceService;

    @Value("${ledger.auth.wechat-appid:}")
    private String wechatAppId;

    @Value("${ledger.auth.wechat-secret:}")
    private String wechatSecret;

    @Value("${ledger.auth.dev-mode:true}")
    private boolean devMode;

    public AuthService(AppUserRepository appUserRepository,
                       UserTokenRepository userTokenRepository,
                       RestTemplate restTemplate,
                       ObjectMapper objectMapper,
                       WorkspaceService workspaceService) {
        this.appUserRepository = appUserRepository;
        this.userTokenRepository = userTokenRepository;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.workspaceService = workspaceService;
    }

    @Transactional
    public LoginResultDto login(LoginRequestDto request) {
        log.info("用户登录开始 devMode={}", devMode);
        String openid = resolveOpenid(request);
        AppUser user = appUserRepository.findByOpenid(openid).orElseGet(() -> {
            AppUser created = new AppUser();
            created.setOpenid(openid);
            created.setNickname(request.getNickname());
            AppUser saved = appUserRepository.save(created);
            log.info("新用户注册 userId={} openid={}", saved.getId(), openid);
            return saved;
        });

        String nickname = request.getNickname();
        if (nickname != null && !nickname.trim().isEmpty() && !nickname.trim().equals(user.getNickname())) {
            user.setNickname(nickname.trim());
            appUserRepository.save(user);
            log.info("更新用户昵称 userId={}", user.getId());
        }

        userTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now());

        String token = UUID.randomUUID().toString().replace("-", "");
        UserToken userToken = new UserToken();
        userToken.setToken(token);
        userToken.setUserId(user.getId());
        userToken.setExpiresAt(LocalDateTime.now().plusDays(TOKEN_DAYS));
        userTokenRepository.save(userToken);
        workspaceService.ensureDefaultWorkspace(user);
        log.info("用户登录成功 userId={} openid={} tokenDays={}", user.getId(), openid, TOKEN_DAYS);

        UserDto userDto = new UserDto();
        userDto.setId(user.getId());
        userDto.setOpenid(user.getOpenid());
        userDto.setNickname(user.getNickname());

        LoginResultDto result = new LoginResultDto();
        result.setToken(token);
        result.setUser(userDto);
        return result;
    }

    private String resolveOpenid(LoginRequestDto request) {
        if (devMode) {
            String devId = request.getDevUserId();
            if (devId == null || devId.trim().isEmpty()) {
                devId = "dev";
            }
            log.info("开发模式登录 devUserId={}", devId.trim());
            return "dev_" + devId.trim();
        }
        return wechatOpenid(request.getCode());
    }

    private String wechatOpenid(String code) {
        if (code == null || code.trim().isEmpty()) {
            log.warn("微信登录失败：缺少 code");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少微信登录 code");
        }
        if (wechatAppId.isEmpty() || wechatSecret.isEmpty()) {
            log.error("微信登录失败：未配置 AppID/Secret");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未配置微信 AppID/Secret");
        }
        log.info("请求微信 jscode2session");
        String url = "https://api.weixin.qq.com/sns/jscode2session"
                + "?appid=" + wechatAppId
                + "&secret=" + wechatSecret
                + "&js_code=" + code
                + "&grant_type=authorization_code";
        String raw;
        try {
            raw = restTemplate.getForObject(url, String.class);
        } catch (RestClientException e) {
            log.warn("微信登录失败：请求 jscode2session 异常", e);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败");
        }
        if (raw == null || raw.trim().isEmpty()) {
            log.warn("微信登录失败：接口无响应");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败");
        }
        Map<String, Object> body;
        try {
            body = objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("微信登录失败：响应不是 JSON raw={}", abbreviate(raw));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败");
        }
        if (body == null) {
            log.warn("微信登录失败：接口无响应");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败");
        }
        Object errcode = body.get("errcode");
        if (errcode != null && !"0".equals(String.valueOf(errcode))) {
            log.warn("微信登录失败 errcode={} errmsg={}", errcode, body.get("errmsg"));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败：" + body.get("errmsg"));
        }
        Object openid = body.get("openid");
        if (openid == null) {
            log.warn("微信登录失败：未获取到 openid raw={}", abbreviate(raw));
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "微信登录失败：未获取到 openid");
        }
        return String.valueOf(openid);
    }

    private String abbreviate(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.replaceAll("\\s+", " ").trim();
        return trimmed.length() <= 200 ? trimmed : trimmed.substring(0, 200) + "...";
    }
}
