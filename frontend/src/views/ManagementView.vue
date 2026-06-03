<template>
  <section class="page-section">
    <div class="two-column">
      <el-card class="clean-card" shadow="never">
        <template #header>
          <div class="card-header"><span>用户管理</span><el-button type="primary">新增用户</el-button></div>
        </template>
        <el-table :data="userRows" stripe>
          <el-table-column prop="name" label="姓名" />
          <el-table-column prop="role" label="角色" />
          <el-table-column prop="status" label="状态" />
          <el-table-column label="操作" width="140"><template #default><el-button link type="primary">编辑</el-button><el-button link type="danger">停用</el-button></template></el-table-column>
        </el-table>
      </el-card>

      <el-card class="clean-card" shadow="never">
        <template #header>
          <div class="card-header"><span>设备管理</span><el-button type="primary">新增设备</el-button></div>
        </template>
        <el-table :data="deviceRows" stripe>
          <el-table-column prop="model" label="型号" />
          <el-table-column prop="type" label="类型" />
          <el-table-column prop="level" label="检修等级" />
          <el-table-column label="操作" width="120"><template #default><el-button link type="primary">维护</el-button></template></el-table-column>
        </el-table>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '@/api/modules'
import type { DeviceRow, UserRow } from '@/types'

const userRows = ref<UserRow[]>([])
const deviceRows = ref<DeviceRow[]>([])

onMounted(async () => {
  const [users, devices] = await Promise.all([api.getUsers(), api.getDevices()])
  userRows.value = users
  deviceRows.value = devices
})
</script>
