package com.medops.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medops.entity.UserErrorRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserErrorRecordMapper extends BaseMapper<UserErrorRecord> {
}
