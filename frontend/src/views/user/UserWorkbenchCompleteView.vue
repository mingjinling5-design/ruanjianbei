<template>
  <div class="workbench-page">
    <UserTopbar />

    <main class="workbench-main">
      <div class="workbench-left-pane">
        <WorkbenchWorkspace />
      </div>
      <WorkbenchCopilot />
    </main>
  </div>
</template>

<script setup lang="ts">
import UserTopbar from '@/components/user/UserTopbar.vue'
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
</style>
