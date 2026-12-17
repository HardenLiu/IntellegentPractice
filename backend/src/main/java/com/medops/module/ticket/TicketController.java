package com.medops.module.ticket;

import com.medops.common.result.PageResult;
import com.medops.common.result.Result;
import com.medops.entity.Ticket;
import com.medops.entity.SysUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 运维工单接口。
 */
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping
    public Result<PageResult<Ticket>> page(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(ticketService.pageTickets(category, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<Ticket> detail(@PathVariable Long id) {
        return Result.success(ticketService.getTicket(id));
    }

    @PostMapping
    public Result<Ticket> create(@RequestBody TicketRequest request) {
        return Result.success(ticketService.createTicket(request));
    }

    @PutMapping("/{id}")
    public Result<Ticket> update(@PathVariable Long id, @RequestBody TicketRequest request) {
        return Result.success(ticketService.updateTicket(id, request));
    }

    @GetMapping("/stats")
    public Result<TicketStats> stats() {
        return Result.success(ticketService.stats());
    }

    @GetMapping("/assignees")
    public Result<List<SysUser>> assignees() {
        return Result.success(ticketService.assignees());
    }
}
