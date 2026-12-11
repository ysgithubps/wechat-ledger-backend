package com.ledger.controller;

import com.ledger.dto.LedgerDtos.InviteCreateResultDto;
import com.ledger.dto.LedgerDtos.InvitePreviewDto;
import com.ledger.dto.LedgerDtos.JoinRequestDto;
import com.ledger.dto.LedgerDtos.WorkspaceCurrentDto;
import com.ledger.service.WorkspaceService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workspace")
public class WorkspaceController {
    private final WorkspaceService workspaceService;

    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @GetMapping("/current")
    public WorkspaceCurrentDto current(@RequestAttribute("userId") Long userId) {
        return workspaceService.current(userId);
    }

    @PostMapping("/invite")
    public InviteCreateResultDto invite(@RequestAttribute("userId") Long userId) {
        return workspaceService.createInvite(userId);
    }

    @GetMapping("/invite/{token}")
    public InvitePreviewDto preview(@PathVariable String token) {
        return workspaceService.previewInvite(token);
    }

    @PostMapping("/join")
    public WorkspaceCurrentDto join(@RequestAttribute("userId") Long userId, @RequestBody JoinRequestDto request) {
        return workspaceService.join(userId, request == null ? null : request.getToken());
    }

    @PostMapping("/leave")
    public WorkspaceCurrentDto leave(@RequestAttribute("userId") Long userId) {
        return workspaceService.leave(userId);
    }

    @DeleteMapping("/members/{userId}")
    public void removeMember(@RequestAttribute("userId") Long userId, @PathVariable("userId") Long targetUserId) {
        workspaceService.removeMember(userId, targetUserId);
    }
}
