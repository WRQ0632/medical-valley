<script setup lang="ts">
import { RouterView } from 'vue-router'
</script>

<template>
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
