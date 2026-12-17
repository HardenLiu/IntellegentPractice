package com.medops.module.admin;

/** 用户状态/角色变更请求。 */
public record UserUpdateRequest(Integer status, String role) {
}
