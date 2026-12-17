package com.medops.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.entity.SysUser;
import com.medops.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 启动时初始化演示账户。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        Long count = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>());
        if (count != null && count > 0) {
            return;
        }
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setNickname("演示管理员");
        admin.setEmail("admin@medops.local");
        admin.setRole("ADMIN");
        admin.setStatus(1);
        sysUserMapper.insert(admin);
        log.info("已创建演示账户: admin / admin123");
    }
}
