<template>
  <div class="not-found">
    <div class="code">404</div>
    <div class="text">页面不存在</div>
    <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
  </div>
</template>

<style scoped>
.not-found { display: flex; flex-direction: column; align-items: center; justify-content: center; height: 60vh; }
.code { font-size: 72px; font-weight: 800; color: #dcdfe6; }
.text { font-size: 16px; color: #909399; margin: 12px 0 24px; }
</style>
