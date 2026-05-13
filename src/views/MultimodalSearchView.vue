<template>
  <section class="page-section">
    <el-card class="clean-card" shadow="never">
      <template #header>
        <div class="card-header"><span>多模态检索条件</span><el-tag>文本 / 图片 / 设备型号</el-tag></div>
      </template>
      <el-form label-position="top" class="search-form">
        <el-form-item label="设备型号">
          <el-select v-model="searchForm.model" filterable placeholder="请选择或搜索设备型号">
            <el-option label="DX-2025 电机控制柜" value="DX-2025" />
            <el-option label="LS-800 传感器模块" value="LS-800" />
            <el-option label="GX-420 高压泵站" value="GX-420" />
          </el-select>
        </el-form-item>
        <el-form-item label="故障描述">
          <el-input v-model="searchForm.text" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="输入故障现象、报警码、检修等级等信息" />
        </el-form-item>
        <el-form-item label="故障图片">
          <el-upload drag action="#" :auto-upload="false" class="upload-box">
            <div class="upload-title">拖拽图片到此处，或点击上传</div>
            <div class="upload-tip">支持 JPG / PNG / WEBP，建议单图不超过 10MB</div>
          </el-upload>
        </el-form-item>
        <el-button type="primary" @click="searched = true">开始智能检索</el-button>
      </el-form>
    </el-card>

    <div v-if="searched" class="result-grid result-spacing">
      <el-card v-for="block in searchResults" :key="block.title" class="clean-card result-card" shadow="never">
        <template #header><span>{{ block.title }}</span></template>
        <p>{{ block.desc }}</p>
        <el-tag v-for="tag in block.tags" :key="tag" class="tag-gap" effect="plain">{{ tag }}</el-tag>
      </el-card>
    </div>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { searchResults } from '@/mock/data'

const searched = ref(false)
const searchForm = reactive({ model: 'DX-2025', text: '运行时异响，设备温度升高，疑似轴承故障' })
</script>

<style scoped>
.search-form {
  display: grid;
  gap: 4px;
}

.upload-box {
  width: 100%;
}

.upload-title {
  font-weight: 700;
  color: #102a43;
  padding-top: 22px;
}

.upload-tip {
  color: #627d98;
  font-size: 13px;
  padding-bottom: 22px;
}

.result-spacing {
  margin-top: 16px;
}

.result-card p {
  color: #486581;
  line-height: 1.7;
}
</style>
