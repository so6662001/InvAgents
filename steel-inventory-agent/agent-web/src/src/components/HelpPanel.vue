<template>
  <div>
    <div class="help-trigger" @click="showPanel = true" v-if="helpData">
      <el-icon size="18"><QuestionFilled /></el-icon>
    </div>

    <el-drawer v-model="showPanel" title="页面帮助" size="320px" direction="rtl">
      <template v-if="helpData">
        <h3 style="margin-top:0">{{ helpData.title }}</h3>
        <p style="color:#606266">{{ helpData.desc }}</p>

        <el-divider content-position="left">操作步骤</el-divider>
        <el-steps direction="vertical" :active="99" finish-status="success" style="margin-left:-10px">
          <el-step v-for="(step, i) in helpData.steps" :key="i" :title="step" />
        </el-steps>

        <el-divider content-position="left">常见问题</el-divider>
        <el-collapse v-if="helpData.faq && helpData.faq.length">
          <el-collapse-item v-for="(item, i) in helpData.faq" :key="i" :title="item.q">
            {{ item.a }}
          </el-collapse-item>
        </el-collapse>
        <p v-else style="color:#c0c4cc">暂无常见问题</p>
      </template>
      <template v-else>
        <el-empty description="该页面暂无帮助信息" />
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { helpContents } from '@/utils/guide'

const route = useRoute()
const showPanel = ref(false)
const helpData = computed(() => helpContents[route.path] || null)
</script>

<style scoped>
.help-trigger {
  position: fixed; bottom: 80px; right: 20px; z-index: 99;
  width: 40px; height: 40px; border-radius: 50%;
  background: #409eff; color: #fff; display: flex; align-items: center; justify-content: center;
  cursor: pointer; box-shadow: 0 2px 12px rgba(64,158,255,0.4);
  transition: transform 0.2s;
}
.help-trigger:hover { transform: scale(1.1); }
</style>
