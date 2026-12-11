package com.ledger.controller;

import com.ledger.dto.LedgerDtos.LoginRequestDto;
import com.ledger.dto.LedgerDtos.LoginResultDto;
import com.ledger.dto.LedgerDtos.UserDto;
import com.ledger.entity.AppUser;
import com.ledger.repository.AppUserRepository;
import com.ledger.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final AppUserRepository appUserRepository;

    public AuthController(AuthService authService, AppUserRepository appUserRepository) {
        this.authService = authService;
        this.appUserRepository = appUserRepository;
    }

    @PostMapping("/login")
    public LoginResultDto login(@RequestBody LoginRequestDto request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserDto me(@RequestAttribute("userId") Long userId) {
        AppUser user = appUserRepository.findById(userId).orElse(null);
        if (user == null) {
            log.warn("查询当前用户失败，用户不存在 userId={}", userId);
            return null;
        }
        log.info("查询当前用户 userId={}", userId);
        UserDto dto = new UserDto();
        dto.setId(user.getId());
        dto.setOpenid(user.getOpenid());
        dto.setNickname(user.getNickname());
        return dto;
    }
}
