<template>
  <section class="page-section search-page">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>检索条件</span>
          <el-tag effect="plain">文本 / 图片 / 设备型号</el-tag>
        </div>
      </template>
      <el-form label-position="top" class="search-form">
        <div class="form-grid">
          <el-form-item label="设备型号">
            <el-select v-model="searchForm.model" filterable placeholder="请选择或搜索设备型号">
              <el-option v-for="item in equipmentModels" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="检修等级">
            <el-select v-model="searchForm.level" placeholder="请选择检修等级">
              <el-option label="一级巡检" value="一级" />
              <el-option label="二级检修" value="二级" />
              <el-option label="三级停机检修" value="三级" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="故障描述">
          <el-input v-model="searchForm.text" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="输入故障现象、报警码、检修等级等信息" />
        </el-form-item>
        <el-form-item label="故障图片">
          <el-upload drag action="#" :auto-upload="false" class="upload-box">
            <div class="upload-title">拖拽图片到此处，或点击上传</div>
            <div class="upload-tip">支持 JPG / PNG / WEBP，建议单图不超过 10MB</div>
          </el-upload>
        </el-form-item>
        <div class="input-actions">
          <el-button>重置</el-button>
          <el-button type="primary" :loading="loading" @click="handleSearch">开始智能检索</el-button>
        </div>
      </el-form>
    </el-card>

    <div v-if="searched" class="result-grid result-spacing">
      <el-card v-for="block in results" :key="block.title" class="clean-card result-card" shadow="never">
        <template #header><span>{{ block.title }}</span></template>
        <p>{{ block.desc }}</p>
        <div>
          <el-tag v-for="tag in block.tags" :key="tag" class="tag-gap" effect="plain">{{ tag }}</el-tag>
        </div>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { api } from '@/api/modules'
import type { EquipmentModel, SearchResultItem } from '@/types'

const searched = ref(true)
const loading = ref(false)
const equipmentModels = ref<EquipmentModel[]>([])
const results = ref<SearchResultItem[]>([])
const searchForm = reactive({ model: 'DX-2025', level: '二级', text: '运行时异响，设备温度升高，疑似轴承故障' })

async function handleSearch() {
  if (loading.value) return
  loading.value = true
  try {
    searched.value = true
    results.value = await api.multimodalSearch({ ...searchForm })
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  equipmentModels.value = await api.getEquipmentModels()
  await handleSearch()
})
</script>

<style scoped>
.search-page {
  display: grid;
  gap: 16px;
}

.search-form {
  display: grid;
  gap: 4px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.upload-box {
  width: 100%;
}

.upload-title {
  font-weight: 700;
  color: var(--soe-ink);
  padding-top: 22px;
}

.upload-tip {
  color: var(--soe-ink-muted);
  font-size: 13px;
  padding-bottom: 22px;
}

.result-spacing {
  margin-top: 0;
}

.result-card {
  border-left: 3px solid var(--soe-primary);
  transition: transform 0.18s ease, border-color 0.18s ease;
}

.result-card:hover {
  transform: translateY(-2px);
  border-color: rgba(124, 135, 248, 0.38);
}

.result-card p {
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

@media (max-width: 760px) {
  .form-grid {
    grid-template-columns: 1fr;
    gap: 0;
  }
}
</style>
