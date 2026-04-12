<template>
  <div v-if="show" class="page-tooltip">
    <div class="tooltip-content">
      <el-icon size="16" style="color:#409eff"><InfoFilled /></el-icon>
      <span>{{ content }}</span>
      <el-button link size="small" @click="dismiss" style="margin-left:8px">知道了</el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { isTooltipDismissed, dismissTooltip, pageTooltips } from '@/utils/guide'

const route = useRoute()
const show = ref(false)
const content = ref('')

const checkTooltip = () => {
  const tip = pageTooltips[route.path]
  if (tip && !isTooltipDismissed(route.path)) {
    content.value = tip.content
    show.value = true
  } else {
    show.value = false
  }
}

const dismiss = () => {
  dismissTooltip(route.path)
  show.value = false
}

onMounted(checkTooltip)
watch(() => route.path, checkTooltip)
</script>

<style scoped>
.page-tooltip {
  position: fixed; top: 70px; right: 20px; z-index: 100;
  animation: slideIn 0.3s ease;
}
.tooltip-content {
  display: flex; align-items: center; gap: 8px;
  background: #ecf5ff; border: 1px solid #b3d8ff; border-radius: 8px;
  padding: 10px 16px; font-size: 13px; color: #409eff;
  box-shadow: 0 2px 12px rgba(64,158,255,0.2);
}
@keyframes slideIn { from { opacity: 0; transform: translateY(-10px); } to { opacity: 1; transform: translateY(0); } }
</style>
