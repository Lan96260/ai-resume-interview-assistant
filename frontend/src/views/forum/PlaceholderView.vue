<template>
  <div class="card" style="text-align:center;padding:60px 20px;">
    <div style="font-size:44px;margin-bottom:14px;">🚧</div>
    <h2 style="font-weight:700;color:var(--text);">该模块正在迁移中</h2>
    <p style="font-size:13px;color:var(--muted);margin-top:10px;">
      原版功能已就绪，正在逐步迁移到 Vue 工程化架构，敬请期待
    </p>
    <div style="margin-top:18px;">
      <button class="sm" @click="goBackToList">← 返回浏览讨论</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
function goBackToList() {
  router.push({ path: '/forum', query: { view: 'list' } })
}
</script>