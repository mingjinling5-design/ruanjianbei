<template>
  <section class="page-section">
    <el-card class="clean-card narrow-card" shadow="never">
      <template #header><span>检修案例上传</span></template>
      <el-form label-position="top">
        <el-form-item label="设备型号">
          <el-input v-model="form.device" placeholder="请输入设备型号，例如 DX-2025" />
        </el-form-item>
        <el-form-item label="故障类型">
          <el-select v-model="form.faultType" placeholder="请选择故障类型">
            <el-option label="温升异常" value="temperature" />
            <el-option label="异响振动" value="noise" />
            <el-option label="报警故障" value="alarm" />
          </el-select>
        </el-form-item>
        <el-form-item label="故障描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请描述故障现象、发生时间、运行状态" />
        </el-form-item>
        <el-form-item label="处理过程">
          <el-input v-model="form.process" type="textarea" :rows="4" placeholder="请填写排查过程、处理步骤、使用工具" />
        </el-form-item>
        <el-form-item label="经验总结">
          <el-input v-model="form.summary" type="textarea" :rows="3" placeholder="请填写经验总结，审核通过后可纳入知识库" />
        </el-form-item>
        <el-form-item label="故障图片 / 附件">
          <el-upload drag action="#" :auto-upload="false">
            <div class="upload-title">上传图片或文档</div>
            <div class="upload-tip">支持 JPG、PNG、PDF、DOCX、TXT</div>
          </el-upload>
        </el-form-item>
        <el-button type="primary" :loading="submitting" @click="submitCase">提交审核</el-button>
      </el-form>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/api/modules'

const submitting = ref(false)
const form = reactive({
  device: 'DX-2025',
  faultType: 'temperature',
  description: '',
  process: '',
  summary: ''
})

async function submitCase() {
  submitting.value = true
  try {
    const row = await api.uploadCase({ ...form })
    ElMessage.success(`${row.title} 已提交审核`)
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.upload-title {
  font-weight: 700;
  padding-top: 20px;
  color: var(--soe-ink);
}

.upload-tip {
  padding-bottom: 20px;
  color: var(--soe-ink-muted);
  font-size: 13px;
}
</style>
