package com.medops.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medops.entity.Ticket;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TicketMapper extends BaseMapper<Ticket> {
}
