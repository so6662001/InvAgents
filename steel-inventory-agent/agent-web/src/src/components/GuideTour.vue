<template>
  <teleport to="body">
    <div v-if="visible" class="tour-overlay" @click.self="skip">
      <div class="tour-popup" :style="popupStyle">
        <div class="tour-step">{{ currentStep + 1 }} / {{ steps.length }}</div>
        <div class="tour-title">{{ currentStepData.title }}</div>
        <div class="tour-content">{{ currentStepData.content }}</div>
        <div class="tour-actions">
          <el-button link @click="skip">跳过</el-button>
          <div>
            <el-button v-if="currentStep > 0" size="small" @click="prev">上一步</el-button>
            <el-button v-if="currentStep < steps.length - 1" type="primary" size="small" @click="next">下一步</el-button>
            <el-button v-else type="primary" size="small" @click="finish">知道了，开始使用</el-button>
          </div>
        </div>
      </div>
    </div>
  </teleport>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getUser } from '@/utils/auth'
import { isTourCompleted, completeTour, tourSteps } from '@/utils/guide'

const visible = ref(false)
const currentStep = ref(0)
const steps = ref([])

const currentStepData = computed(() => steps.value[currentStep.value] || { title: '', content: '' })
const popupStyle = computed(() => ({ top: `${120 + currentStep.value * 20}px` }))

const next = () => { if (currentStep.value < steps.value.length - 1) currentStep.value++ }
const prev = () => { if (currentStep.value > 0) currentStep.value-- }
const skip = () => { visible.value = false; completeTour() }
const finish = () => { visible.value = false; completeTour() }

onMounted(() => {
  if (isTourCompleted()) return
  const user = getUser()
  if (!user || !user.roleCode) return
  const roleSteps = tourSteps[user.roleCode]
  if (roleSteps && roleSteps.length > 0) {
    steps.value = roleSteps
    setTimeout(() => { visible.value = true }, 1000)
  }
})
</script>

<style scoped>
.tour-overlay {
  position: fixed; top: 0; left: 0; right: 0; bottom: 0;
  background: rgba(0,0,0,0.5); z-index: 9999;
  display: flex; align-items: center; justify-content: center;
}
.tour-popup {
  background: #fff; border-radius: 12px; padding: 24px; width: 400px; max-width: 90vw;
  box-shadow: 0 8px 30px rgba(0,0,0,0.3);
}
.tour-step { font-size: 12px; color: #909399; margin-bottom: 8px; }
.tour-title { font-size: 18px; font-weight: 700; color: #303133; margin-bottom: 8px; }
.tour-content { font-size: 14px; color: #606266; line-height: 1.6; margin-bottom: 16px; }
.tour-actions { display: flex; justify-content: space-between; align-items: center; }
</style>
