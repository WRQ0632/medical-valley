<script setup lang="ts">
import { RouterView } from 'vue-router'
import { ElAlert, ElButton } from 'element-plus'
import { dictError, dictLoading, loadAllDicts } from '@/services/dict'

const reloadDicts = () => { void loadAllDicts().catch(() => { /* 失败状态由字典服务维护。 */ }) }
</script>

<template>
  <ElAlert v-if="dictError" :title="dictError" type="error" :closable="false" show-icon>
    <ElButton :loading="dictLoading" @click="reloadDicts">重新加载</ElButton>
  </ElAlert>
  <RouterView />
</template>

<style>
/* 全局样式 - 允许滚动 */
html,
body {
  margin: 0;
  padding: 0;
  overflow: auto !important;
  min-width: 1024px;
}

#app {
  min-height: 100vh;
  overflow: auto !important;
}
</style>
