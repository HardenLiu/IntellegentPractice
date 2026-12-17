package com.medops.module.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medops.common.exception.BusinessException;
import com.medops.common.security.JwtTokenProvider;
import com.medops.common.security.SecurityUtils;
import com.medops.entity.SysUser;
import com.medops.mapper.SysUserMapper;
import com.medops.module.auth.dto.LoginRequest;
import com.medops.module.auth.dto.LoginResponse;
import com.medops.module.auth.dto.RegisterRequest;
import com.medops.module.auth.dto.UserInfoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证服务。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public UserInfoResponse register(RegisterRequest req) {
        Long exists = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                ? req.getUsername() : req.getNickname());
        user.setEmail(req.getEmail());
        user.setRole("STUDENT");
        user.setStatus(1);
        sysUserMapper.insert(user);
        return toUserInfo(user);
    }

    public LoginResponse login(LoginRequest req) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw BusinessException.unauthorized("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw BusinessException.forbidden("账户已被禁用");
        }
        String token = tokenProvider.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, "Bearer", toUserInfo(user));
    }

    public UserInfoResponse currentUser() {
        SysUser user = sysUserMapper.selectById(SecurityUtils.getCurrentUserId());
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        return toUserInfo(user);
    }

    private UserInfoResponse toUserInfo(SysUser user) {
        return new UserInfoResponse(user.getId(), user.getUsername(), user.getNickname(),
                user.getEmail(), user.getAvatar(), user.getRole());
    }
}
