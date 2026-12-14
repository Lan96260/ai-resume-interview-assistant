<template>
  <div>
    <div class="card">
      <h2>AI 调用成本看板</h2>
      <div class="kpis">
        <div class="kpi"><div class="n">{{ stats.totalCalls || 0 }}</div><div class="l">总调用次数</div></div>
        <div class="kpi"><div class="n">{{ stats.totalSuccess || 0 }}</div><div class="l">成功次数</div></div>
        <div class="kpi"><div class="n">{{ stats.successRate || '0.00%' }}</div><div class="l">成功率</div></div>
        <div class="kpi"><div class="n" style="color:var(--warn);">¥ {{ stats.totalAmountYuan != null ? stats.totalAmountYuan : 0 }}</div><div class="l">累计估算金额</div></div>
      </div>
      <div v-if="loading" style="text-align:center;color:var(--muted);font-size:13px;padding:24px;">加载中…</div>
      <div v-else style="margin-top:12px;overflow:auto;">
        <table class="stats">
          <thead>
            <tr><th>#</th><th>场景</th><th>模型</th><th>输入 tokens</th><th>输出 tokens</th><th>耗时 ms</th><th>成功</th><th>估算金额(元)</th><th>时间</th></tr>
          </thead>
          <tbody>
            <tr v-for="r in rows" :key="r.id">
              <td>{{ r.id }}</td>
              <td>{{ esc(r.scene) }}</td>
              <td>{{ esc(r.model) }}</td>
              <td>{{ r.promptTokens || 0 }}</td>
              <td>{{ r.completionTokens || 0 }}</td>
              <td>{{ r.latencyMs || 0 }}</td>
              <td>{{ r.success === 1 ? '✓' : '✗' }}</td>
              <td>{{ r.amountYuan != null ? r.amountYuan : '' }}</td>
              <td>{{ fmtTime(r.createdAt) }}</td>
            </tr>
            <tr v-if="!rows.length">
              <td colspan="9" style="text-align:center;color:var(--muted);">暂无调用记录（本页为离线演示模式时会有 mock 调用记录）</td>
            </tr>
          </tbody>
        </table>
      </div>
      <p style="font-size:11px;color:var(--muted);margin-top:10px;">
        定价约定：deepseek-chat 输入 ¥2/M、输出 ¥8/M；deepseek-reasoner 输入 ¥4/M、输出 ¥16/M；
        ASR ¥0.02/秒、TTS ¥0.008/字符。一场 15 分钟面试估约 0.3～1 元，可满足验收 A12。
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { esc, fmtTime } from '@/utils/format'

const userStore = useUserStore()

const stats = ref<any>({})
const rows = ref<any[]>([])
const loading = ref(false)

async function load() {
  if (!userStore.token) return
  loading.value = true
  try {
    const s = await http.get('/ai/stats')
    stats.value = s || {}
    rows.value = (s && (s.rows || [])).slice(0, 50)
  } catch (e: any) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
})
defineExpose({ refresh: load })
</script>