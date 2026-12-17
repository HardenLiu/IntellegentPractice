<template>
  <div class="header-bar">
    <div class="header-bar__breadcrumb">
      <span class="text-muted">MedOps Lab</span>
      <span class="header-bar__sep">/</span>
      <span>{{ route.meta.title }}</span>
    </div>
    <div class="header-bar__right">
      <el-dropdown trigger="click" @command="onCommand">
        <span class="header-bar__user">
          <el-avatar :size="28" class="header-bar__avatar">
            {{ initial }}
          </el-avatar>
          <span>{{ userStore.user?.nickname || userStore.user?.username || '未登录' }}</span>
          <el-icon><ArrowDown /></el-icon>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="logout">
              <el-icon><SwitchButton /></el-icon> 退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const initial = computed(() => {
  const name = userStore.user?.nickname || userStore.user?.username || '?'
  return name.charAt(0).toUpperCase()
})

onMounted(() => {
  if (!userStore.user) {
    userStore.fetchMe().catch(() => {})
  }
})

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
</script>

<style scoped>
.header-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.header-bar__breadcrumb {
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.header-bar__sep {
  color: var(--medops-border);
}

.header-bar__user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--medops-text);
  outline: none;
}

.header-bar__avatar {
  background: var(--medops-accent-dim);
  color: #04110d;
  font-weight: 700;
}
</style>
