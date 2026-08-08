<template>
  <div class="workbench-page">
    <nav class="workbench-topbar">
      <RouterLink class="workbench-logo" to="/user/home" aria-label="返回首页">
        <i class="fa-solid fa-cube" aria-hidden="true"></i>
        <span>智能设备检修系统</span>
      </RouterLink>

      <div class="workbench-nav-links" aria-label="用户端主导航">
        <RouterLink to="/user/home">首页</RouterLink>
        <RouterLink class="is-current" to="/user/workbench">工作台</RouterLink>
        <RouterLink to="/user/tasks">任务中心</RouterLink>
        <RouterLink to="/user/knowledge">智能知识库</RouterLink>
        <RouterLink to="/user/devices">设备台账</RouterLink>
      </div>

      <UserTopbarActions />
    </nav>

    <main class="workbench-main">
      <div class="workbench-left-pane">
        <WorkbenchWorkspace />
      </div>
      <WorkbenchCopilot />
    </main>
  </div>
</template>

<script setup lang="ts">
import UserTopbarActions from '@/components/user/UserTopbarActions.vue'
import WorkbenchCopilot from '@/components/user/WorkbenchCopilot.vue'
import WorkbenchWorkspace from '@/components/user/WorkbenchWorkspace.vue'
</script>

<style scoped>
.workbench-page {
  display: flex;
  height: 100vh;
  flex-direction: column;
  overflow: hidden;
  background: oklch(0.96 0.009 250);
  color: oklch(0.31 0.035 255);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
}

.workbench-topbar {
  z-index: 50;
  display: flex;
  height: 56px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  background: oklch(0.42 0.14 258);
  padding: 0 24px;
  color: oklch(0.98 0.01 255);
  box-shadow: 0 3px 10px oklch(0.3 0.08 258 / 0.2);
}

.workbench-logo {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 11px;
  color: inherit;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: .02em;
  text-decoration: none;
}

.workbench-logo i {
  font-size: 22px;
}

.workbench-nav-links {
  display: flex;
  min-width: 0;
  align-self: stretch;
  align-items: center;
  gap: 3px;
}

.workbench-nav-links a {
  display: inline-flex;
  height: 40px;
  align-items: center;
  border-radius: 7px;
  padding: 0 16px;
  color: oklch(0.95 0.015 255);
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
  transition: background-color .18s ease;
  white-space: nowrap;
}

.workbench-nav-links a:hover,
.workbench-nav-links a:focus-visible {
  background: oklch(0.98 0.01 255 / 0.12);
  outline: none;
}

.workbench-nav-links a.is-current {
  background: oklch(0.98 0.01 255 / 0.18);
  box-shadow: inset 0 -2px 0 oklch(0.98 0.01 255);
}

.workbench-main {
  display: flex;
  min-height: 0;
  flex: 1 1 auto;
  overflow: hidden;
}

.workbench-left-pane {
  min-width: 0;
  flex: 1 1 auto;
  overflow-y: auto;
  padding: 16px;
}

@media (max-width: 1120px) {
  .workbench-topbar {
    gap: 12px;
    padding: 0 16px;
  }

  .workbench-logo span {
    display: none;
  }

  .workbench-nav-links a {
    padding: 0 11px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .workbench-nav-links a {
    transition: none;
  }
}
</style>
