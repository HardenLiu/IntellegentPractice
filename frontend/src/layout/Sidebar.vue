<template>
  <div class="sidebar">
    <div class="sidebar__brand">
      <span class="sidebar__logo">⌬</span>
      <div>
        <div class="sidebar__title">MedOps Lab</div>
        <div class="sidebar__subtitle">智慧医疗运维实训平台</div>
      </div>
    </div>

    <el-menu
      :default-active="activeMenu"
      router
      class="sidebar__menu"
      background-color="transparent"
      text-color="#8ba3a0"
      active-text-color="#2dd4a8"
    >
      <el-menu-item-group title="学习中心">
        <el-menu-item index="/dashboard">
          <el-icon><Odometer /></el-icon>
          <span>学习首页</span>
        </el-menu-item>
        <el-menu-item index="/learning-paths">
          <el-icon><Guide /></el-icon>
          <span>学习路线</span>
        </el-menu-item>
        <el-menu-item index="/knowledge">
          <el-icon><Collection /></el-icon>
          <span>知识库</span>
        </el-menu-item>
      </el-menu-item-group>

      <el-menu-item-group title="实验室">
        <el-menu-item index="/labs/his-server">
          <el-icon><Monitor /></el-icon>
          <span>Linux 实验室</span>
        </el-menu-item>
        <el-menu-item index="/labs/network-lab">
          <el-icon><Connection /></el-icon>
          <span>网络实验室</span>
        </el-menu-item>
        <el-menu-item index="/labs/mysql-server">
          <el-icon><Coin /></el-icon>
          <span>数据库实验室</span>
        </el-menu-item>
        <el-menu-item index="/labs/java-server">
          <el-icon><CoffeeCup /></el-icon>
          <span>Java 应用运维</span>
        </el-menu-item>
        <el-menu-item index="/labs/docker-host">
          <el-icon><Box /></el-icon>
          <span>Docker 实验室</span>
        </el-menu-item>
      </el-menu-item-group>

      <el-menu-item-group title="医疗与故障">
        <el-menu-item index="/medical">
          <el-icon><FirstAidKit /></el-icon>
          <span>智慧医疗知识中心</span>
        </el-menu-item>
        <el-menu-item index="/fault-sim">
          <el-icon><WarningFilled /></el-icon>
          <span>故障模拟中心</span>
        </el-menu-item>
      </el-menu-item-group>

      <el-menu-item-group title="评估">
        <el-menu-item index="/monitoring">
          <el-icon><DataLine /></el-icon>
          <span>监控中心</span>
        </el-menu-item>
        <el-menu-item index="/interview">
          <el-icon><ChatDotRound /></el-icon>
          <span>面试题库</span>
        </el-menu-item>
        <el-menu-item index="/assessment">
          <el-icon><TrendCharts /></el-icon>
          <span>学习评估</span>
        </el-menu-item>
      </el-menu-item-group>

      <el-menu-item-group title="运维中心">
        <el-menu-item index="/tickets">
          <el-icon><Tickets /></el-icon>
          <span>运维工单</span>
        </el-menu-item>
        <el-menu-item index="/logs">
          <el-icon><Document /></el-icon>
          <span>日志中心</span>
        </el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin">
          <el-icon><Setting /></el-icon>
          <span>后台管理</span>
        </el-menu-item>
      </el-menu-item-group>
    </el-menu>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const userStore = useUserStore()
const activeMenu = computed(() => route.path)
const isAdmin = computed(() => userStore.user?.role === 'ADMIN')
</script>

<style scoped>
.sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px;
  border-bottom: 1px solid var(--medops-border);
}

.sidebar__logo {
  font-size: 28px;
  color: var(--medops-accent);
}

.sidebar__title {
  font-size: 17px;
  font-weight: 700;
  color: var(--medops-text);
  letter-spacing: 0.5px;
}

.sidebar__subtitle {
  font-size: 11px;
  color: var(--medops-text-muted);
}

.sidebar__menu {
  border-right: none;
  flex: 1;
  padding: 8px 0;
}

.sidebar__menu :deep(.el-menu-item) {
  height: 42px;
  line-height: 42px;
}

.sidebar__menu :deep(.el-menu-item-group__title) {
  padding: 12px 20px 4px;
  font-size: 11px;
  color: #55706c;
  letter-spacing: 1px;
}
</style>
