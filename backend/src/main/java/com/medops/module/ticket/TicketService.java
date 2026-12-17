package com.medops.module.ticket;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.medops.common.exception.BusinessException;
import com.medops.common.result.PageResult;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.Ticket;
import com.medops.entity.SysUser;
import com.medops.mapper.TicketMapper;
import com.medops.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 运维工单服务：学员报障、管理员处理与统计。
 */
@Service
@RequiredArgsConstructor
public class TicketService {

    public static final String ROLE_ADMIN = "ADMIN";
    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final TicketMapper ticketMapper;
    private final SysUserMapper sysUserMapper;

    private boolean isAdmin() {
        return ROLE_ADMIN.equals(SecurityUtils.getCurrentUser().getRole());
    }

    public PageResult<Ticket> pageTickets(String category, String status, int page, int size) {
        Long userId = SecurityUtils.getCurrentUserId();
        LambdaQueryWrapper<Ticket> qw = new LambdaQueryWrapper<>();
        if (!isAdmin()) {
            qw.eq(Ticket::getCreatorId, userId);
        }
        if (category != null && !category.isBlank()) {
            qw.eq(Ticket::getCategory, category);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(Ticket::getStatus, status);
        }
        qw.orderByDesc(Ticket::getId);
        return PageResult.of(ticketMapper.selectPage(new Page<>(page, size), qw));
    }

    public Ticket getTicket(Long id) {
        Ticket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在");
        }
        if (!isAdmin() && !ticket.getCreatorId().equals(SecurityUtils.getCurrentUserId())) {
            throw BusinessException.forbidden("无权查看该工单");
        }
        return ticket;
    }

    @Transactional
    public Ticket createTicket(TicketRequest request) {
        if (request.title() == null || request.title().isBlank()) {
            throw new BusinessException("请填写工单标题");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        Ticket ticket = new Ticket();
        ticket.setTicketNo("TK" + LocalDateTime.now().format(NO_FMT)
                + ThreadLocalRandom.current().nextInt(100, 999));
        ticket.setTitle(request.title().trim());
        ticket.setCategory(request.category() == null ? "其他" : request.category());
        ticket.setPriority(request.priority() == null ? "MEDIUM" : request.priority());
        ticket.setDescription(request.description());
        ticket.setStatus("PENDING");
        ticket.setCreatorId(userId);
        ticketMapper.insert(ticket);
        return ticket;
    }

    @Transactional
    public Ticket updateTicket(Long id, TicketRequest request) {
        Ticket ticket = getTicket(id);
        if (isAdmin()) {
            if (request.status() != null && !request.status().isBlank()) {
                ticket.setStatus(request.status());
                if ("RESOLVED".equals(request.status()) && ticket.getResolvedAt() == null) {
                    ticket.setResolvedAt(LocalDateTime.now());
                }
            }
            if (request.assigneeId() != null) {
                ticket.setAssigneeId(request.assigneeId());
            }
        } else if (!ticket.getCreatorId().equals(SecurityUtils.getCurrentUserId())) {
            throw BusinessException.forbidden("无权修改该工单");
        }
        if (request.title() != null && !request.title().isBlank()) {
            ticket.setTitle(request.title().trim());
        }
        if (request.priority() != null && !request.priority().isBlank()) {
            ticket.setPriority(request.priority());
        }
        if (request.category() != null && !request.category().isBlank()) {
            ticket.setCategory(request.category());
        }
        if (request.description() != null) {
            ticket.setDescription(request.description());
        }
        if (request.solution() != null) {
            ticket.setSolution(request.solution());
        }
        ticketMapper.updateById(ticket);
        return ticket;
    }

    public TicketStats stats() {
        Long userId = SecurityUtils.getCurrentUserId();
        LambdaQueryWrapper<Ticket> qw = new LambdaQueryWrapper<>();
        if (!isAdmin()) {
            qw.eq(Ticket::getCreatorId, userId);
        }
        List<Ticket> all = ticketMapper.selectList(qw);
        long total = all.size();
        long pending = all.stream().filter(t -> "PENDING".equals(t.getStatus()) || "ASSIGNED".equals(t.getStatus())).count();
        long processing = all.stream().filter(t -> "PROCESSING".equals(t.getStatus())).count();
        long resolved = all.stream().filter(t -> "RESOLVED".equals(t.getStatus()) || "CLOSED".equals(t.getStatus())).count();
        Map<String, Long> byCategory = all.stream()
                .collect(Collectors.groupingBy(Ticket::getCategory, Collectors.counting()));
        return new TicketStats(total, pending, processing, resolved, byCategory);
    }

    public List<SysUser> assignees() {
        if (!isAdmin()) {
            return List.of();
        }
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getRole, ROLE_ADMIN).orderByAsc(SysUser::getId));
    }
}
