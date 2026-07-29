<template>
  <nav :class="['bg-[#16428c] text-white shadow-md', props.compactMobile ? 'px-3 sm:px-6' : 'px-6']">
    <div :class="['flex h-14 items-center justify-between', props.compactMobile ? 'gap-2' : 'gap-4']">
      <router-link to="/admin/overview" class="flex shrink-0 items-center gap-3">
        <i class="fa-solid fa-cube text-2xl"></i>
        <b :class="props.compactMobile ? 'text-base sm:text-xl' : 'text-xl'">智能设备检修系统</b>
      </router-link>
      <div class="flex min-w-0 flex-1 items-center justify-center gap-1 overflow-x-auto text-sm font-bold">
        <router-link v-for="item in items" :key="item.to" :to="item.to" class="whitespace-nowrap rounded px-3 py-2 transition hover:bg-white/10" :class="isActive(item.to) ? 'bg-white/20' : ''">
          {{ item.label }}
        </router-link>
      </div>
      <router-link to="/admin/overview" :class="['shrink-0 rounded-lg bg-white/10 py-2 text-sm hover:bg-white/20', props.compactMobile ? 'px-2 sm:px-4' : 'px-4']">管理后台</router-link>
    </div>
  </nav>
</template>

<script setup lang="ts">
import { useRoute } from 'vue-router'

const props = withDefaults(defineProps<{ compactMobile?: boolean }>(), {
  compactMobile: false
})
const route = useRoute()
const items = [
  { label: '质量回归', to: '/admin/quality' },
  { label: '运维驾驶舱', to: '/admin/operations' },
  { label: '工单分派', to: '/admin/orders/dispatch' },
  { label: '班组设置', to: '/admin/users/teams' },
  { label: '安全许可', to: '/admin/audit/permits' },
  { label: '备件管理', to: '/admin/spare-parts' },
  { label: '维护计划', to: '/admin/devices/maintenance' }
]

function isActive(path: string) {
  return route.path === path
}
</script>
