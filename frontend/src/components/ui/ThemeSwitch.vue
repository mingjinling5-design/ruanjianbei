<template>
  <el-dropdown trigger="click" @command="handleCommand">
    <el-button class="theme-switch" plain>
      <el-icon>
        <Monitor v-if="theme.mode === 'system'" />
        <Moon v-else-if="theme.mode === 'dark'" />
        <Sunny v-else />
      </el-icon>
      {{ theme.modeLabel }}
    </el-button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item command="system" :class="{ active: theme.mode === 'system' }">
          <el-icon><Monitor /></el-icon>跟随系统
        </el-dropdown-item>
        <el-dropdown-item command="dark" :class="{ active: theme.mode === 'dark' }">
          <el-icon><Moon /></el-icon>深色
        </el-dropdown-item>
        <el-dropdown-item command="light" :class="{ active: theme.mode === 'light' }">
          <el-icon><Sunny /></el-icon>浅色
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { Monitor, Moon, Sunny } from '@element-plus/icons-vue'
import { useThemeStore } from '@/stores/theme'
import type { ThemeMode } from '@/types'

const theme = useThemeStore()

function handleCommand(command: string | number | object) {
  theme.setMode(command as ThemeMode)
}
</script>

<style scoped>
.theme-switch {
  min-width: 116px;
}

:deep(.el-icon) {
  margin-right: 4px;
}

:global(.el-dropdown-menu__item.active) {
  color: var(--soe-accent);
  background: var(--soe-accent-soft);
}
</style>
