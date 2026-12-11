package com.ledger.service;

import com.ledger.dto.LedgerDtos.InviteCreateResultDto;
import com.ledger.dto.LedgerDtos.InvitePreviewDto;
import com.ledger.dto.LedgerDtos.WorkspaceCurrentDto;
import com.ledger.dto.LedgerDtos.WorkspaceMemberDto;
import com.ledger.entity.AppUser;
import com.ledger.entity.Workspace;
import com.ledger.entity.WorkspaceInvite;
import com.ledger.entity.WorkspaceMember;
import com.ledger.repository.AppUserRepository;
import com.ledger.repository.WorkspaceInviteRepository;
import com.ledger.repository.WorkspaceMemberRepository;
import com.ledger.repository.WorkspaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class WorkspaceService {
    private static final Logger log = LoggerFactory.getLogger(WorkspaceService.class);
    private static final long INVITE_DAYS = 7;

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final WorkspaceInviteRepository workspaceInviteRepository;
    private final AppUserRepository appUserRepository;

    public WorkspaceService(WorkspaceRepository workspaceRepository,
                            WorkspaceMemberRepository workspaceMemberRepository,
                            WorkspaceInviteRepository workspaceInviteRepository,
                            AppUserRepository appUserRepository) {
        this.workspaceRepository = workspaceRepository;
        this.workspaceMemberRepository = workspaceMemberRepository;
        this.workspaceInviteRepository = workspaceInviteRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public Workspace ensureDefaultWorkspace(AppUser user) {
        if (user.getActiveWorkspaceId() != null
                && workspaceMemberRepository.existsByWorkspaceIdAndUserId(user.getActiveWorkspaceId(), user.getId())) {
            return workspaceRepository.findById(user.getActiveWorkspaceId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "当前工作空间不存在"));
        }
        Workspace existing = workspaceRepository.findByOwnerUserId(user.getId()).orElse(null);
        if (existing == null) {
            existing = new Workspace();
            existing.setName(buildDefaultName(user));
            existing.setOwnerUserId(user.getId());
            existing = workspaceRepository.save(existing);
            WorkspaceMember member = new WorkspaceMember();
            member.setWorkspaceId(existing.getId());
            member.setUserId(user.getId());
            member.setRole("OWNER");
            workspaceMemberRepository.save(member);
            log.info("创建默认工作空间 workspaceId={} userId={}", existing.getId(), user.getId());
        } else if (!workspaceMemberRepository.existsByWorkspaceIdAndUserId(existing.getId(), user.getId())) {
            WorkspaceMember member = new WorkspaceMember();
            member.setWorkspaceId(existing.getId());
            member.setUserId(user.getId());
            member.setRole("OWNER");
            workspaceMemberRepository.save(member);
        }
        if (user.getActiveWorkspaceId() == null || !user.getActiveWorkspaceId().equals(existing.getId())) {
            user.setActiveWorkspaceId(existing.getId());
            appUserRepository.save(user);
        }
        return existing;
    }

    @Transactional
    public Long requireActiveWorkspaceId(Long userId) {
        AppUser user = requireUser(userId);
        Long workspaceId = user.getActiveWorkspaceId();
        if (workspaceId == null) {
            return ensureDefaultWorkspace(user).getId();
        }
        if (!workspaceMemberRepository.existsByWorkspaceIdAndUserId(workspaceId, userId)) {
            log.warn("非成员访问工作空间 userId={} workspaceId={}", userId, workspaceId);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问当前台账");
        }
        return workspaceId;
    }

    public void requireOwner(Long userId, Long workspaceId) {
        WorkspaceMember member = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问当前台账"));
        if (!"OWNER".equals(member.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    @Transactional(readOnly = true)
    public WorkspaceCurrentDto current(Long userId) {
        Long workspaceId = requireActiveWorkspaceId(userId);
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "工作空间不存在"));
        WorkspaceMember me = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问当前台账"));

        List<WorkspaceMemberDto> members = new ArrayList<>();
        for (WorkspaceMember member : workspaceMemberRepository.findByWorkspaceIdOrderByIdAsc(workspaceId)) {
            AppUser memberUser = appUserRepository.findById(member.getUserId()).orElse(null);
            WorkspaceMemberDto dto = new WorkspaceMemberDto();
            dto.setUserId(member.getUserId());
            dto.setNickname(memberUser == null ? null : memberUser.getNickname());
            dto.setRole(member.getRole());
            members.add(dto);
        }

        WorkspaceCurrentDto dto = new WorkspaceCurrentDto();
        dto.setId(workspace.getId());
        dto.setName(workspace.getName());
        dto.setMyRole(me.getRole());
        dto.setMembers(members);
        return dto;
    }

    @Transactional
    public InviteCreateResultDto createInvite(Long userId) {
        Long workspaceId = requireActiveWorkspaceId(userId);
        requireOwner(userId, workspaceId);
        String token = UUID.randomUUID().toString().replace("-", "");
        WorkspaceInvite invite = new WorkspaceInvite();
        invite.setToken(token);
        invite.setWorkspaceId(workspaceId);
        invite.setCreatedBy(userId);
        invite.setExpiresAt(LocalDateTime.now().plusDays(INVITE_DAYS));
        workspaceInviteRepository.save(invite);
        log.info("生成邀请 workspaceId={} userId={} tokenPrefix={}", workspaceId, userId, abbreviateToken(token));

        InviteCreateResultDto dto = new InviteCreateResultDto();
        dto.setToken(token);
        dto.setPath("/pages/invite/index?token=" + token);
        dto.setTitle("邀请你共同管理经营台账");
        return dto;
    }

    @Transactional(readOnly = true)
    public InvitePreviewDto previewInvite(String token) {
        InvitePreviewDto dto = new InvitePreviewDto();
        WorkspaceInvite invite = workspaceInviteRepository.findByToken(token).orElse(null);
        if (invite == null || invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            dto.setValid(false);
            dto.setMessage(invite == null ? "邀请不存在或已失效" : "邀请已过期");
            return dto;
        }
        Workspace workspace = workspaceRepository.findById(invite.getWorkspaceId()).orElse(null);
        AppUser inviter = appUserRepository.findById(invite.getCreatedBy()).orElse(null);
        if (workspace == null) {
            dto.setValid(false);
            dto.setMessage("邀请对应的台账不存在");
            return dto;
        }
        dto.setValid(true);
        dto.setWorkspaceName(workspace.getName());
        dto.setInviterNickname(inviter == null ? null : inviter.getNickname());
        dto.setMessage("邀请有效");
        return dto;
    }

    @Transactional
    public WorkspaceCurrentDto join(Long userId, String token) {
        if (token == null || token.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少邀请 token");
        }
        WorkspaceInvite invite = workspaceInviteRepository.findByToken(token.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "邀请不存在或已失效"));
        if (invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "邀请已过期");
        }
        Workspace workspace = workspaceRepository.findById(invite.getWorkspaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "邀请对应的台账不存在"));
        AppUser user = requireUser(userId);
        ensureDefaultWorkspace(user);

        if (!workspaceMemberRepository.existsByWorkspaceIdAndUserId(workspace.getId(), userId)) {
            WorkspaceMember member = new WorkspaceMember();
            member.setWorkspaceId(workspace.getId());
            member.setUserId(userId);
            member.setRole("MEMBER");
            workspaceMemberRepository.save(member);
            log.info("加入工作空间 workspaceId={} userId={} tokenPrefix={}",
                    workspace.getId(), userId, abbreviateToken(token));
        } else {
            log.info("已是成员，切换当前空间 workspaceId={} userId={}", workspace.getId(), userId);
        }
        user.setActiveWorkspaceId(workspace.getId());
        appUserRepository.save(user);
        return current(userId);
    }

    @Transactional
    public WorkspaceCurrentDto leave(Long userId) {
        Long workspaceId = requireActiveWorkspaceId(userId);
        WorkspaceMember member = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问当前台账"));
        if ("OWNER".equals(member.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "管理员不能退出自己的台账");
        }
        workspaceMemberRepository.deleteByWorkspaceIdAndUserId(workspaceId, userId);
        AppUser user = requireUser(userId);
        Workspace owned = ensureDefaultWorkspace(user);
        user.setActiveWorkspaceId(owned.getId());
        appUserRepository.save(user);
        log.info("退出工作空间 fromWorkspaceId={} userId={} backTo={}", workspaceId, userId, owned.getId());
        return current(userId);
    }

    @Transactional
    public void removeMember(Long ownerUserId, Long targetUserId) {
        Long workspaceId = requireActiveWorkspaceId(ownerUserId);
        requireOwner(ownerUserId, workspaceId);
        Workspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "工作空间不存在"));
        if (workspace.getOwnerUserId().equals(targetUserId) || ownerUserId.equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能移除管理员");
        }
        WorkspaceMember target = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "成员不存在"));
        if ("OWNER".equals(target.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能移除管理员");
        }
        workspaceMemberRepository.deleteByWorkspaceIdAndUserId(workspaceId, targetUserId);
        AppUser targetUser = appUserRepository.findById(targetUserId).orElse(null);
        if (targetUser != null && workspaceId.equals(targetUser.getActiveWorkspaceId())) {
            Workspace owned = ensureDefaultWorkspace(targetUser);
            targetUser.setActiveWorkspaceId(owned.getId());
            appUserRepository.save(targetUser);
        }
        log.info("移除成员 workspaceId={} ownerUserId={} targetUserId={}", workspaceId, ownerUserId, targetUserId);
    }

    private AppUser requireUser(Long userId) {
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户不存在"));
    }

    private String buildDefaultName(AppUser user) {
        String nickname = user.getNickname();
        if (nickname == null || nickname.trim().isEmpty()) {
            return "用户的台账";
        }
        return nickname.trim() + "的台账";
    }

    private String abbreviateToken(String token) {
        if (token == null || token.length() < 8) {
            return "****";
        }
        return token.substring(0, 4) + "..." + token.substring(token.length() - 4);
    }
}
