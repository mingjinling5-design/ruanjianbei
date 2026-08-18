<template>
  <div class="knowledge-image-thumb">
    <img v-if="src" :src="src" :alt="alt" loading="lazy" @error="src = ''">
    <div v-else class="image-placeholder"><i class="fa-solid fa-image"></i><span>图片预览不可用</span></div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { api } from '@/api/modules'

const props = defineProps<{ imageId?: string; imageUrl?: string; alt: string }>()
const src = ref('')

async function load() {
  const imageId = String(props.imageId || '').trim()
  const direct = String(props.imageUrl || '').trim()
  if (imageId) {
    try {
      const value = await api.getKnowledgeImageFile(imageId)
      const blob = value instanceof Blob ? value : new Blob([value as unknown as BlobPart])
      src.value = URL.createObjectURL(blob)
      return
    } catch { /* 受保护的图片不可用时显示占位，不暴露内部描述 */ }
  }
  if (/^(https?:|data:image\/|blob:)/i.test(direct)) src.value = direct
}
onMounted(() => { void load() })
onBeforeUnmount(() => { if (src.value.startsWith('blob:')) URL.revokeObjectURL(src.value) })
</script>

<style scoped>
.knowledge-image-thumb { min-height: 120px; overflow: hidden; border: 1px solid #e2e8f0; border-radius: 10px; background: #f8fafc; }
.knowledge-image-thumb img { display: block; width: 100%; max-height: 230px; object-fit: contain; }
.image-placeholder { display: flex; min-height: 120px; align-items: center; justify-content: center; gap: 7px; color: #94a3b8; font-size: 11px; }
</style>
