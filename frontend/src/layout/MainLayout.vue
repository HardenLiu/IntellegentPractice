<template>
  <el-container class="layout">
    <el-aside width="230px" class="layout__aside">
      <Sidebar />
    </el-aside>
    <el-container>
      <el-header height="56px" class="layout__header">
        <HeaderBar />
      </el-header>
      <el-main class="layout__main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import Sidebar from './Sidebar.vue'
import HeaderBar from './HeaderBar.vue'
</script>

<style scoped>
.layout {
  height: 100vh;
}

.layout__aside {
  background: var(--medops-panel);
  border-right: 1px solid var(--medops-border);
  overflow-y: auto;
}

.layout__header {
  background: var(--medops-panel);
  border-bottom: 1px solid var(--medops-border);
  display: flex;
  align-items: center;
  padding: 0 20px;
}

.layout__main {
  background: var(--medops-bg);
  padding: 0;
  overflow-y: auto;
}
</style>
