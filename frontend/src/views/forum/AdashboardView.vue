<template>
  <div>
    <div class="card">
      <h2>平台数据总览</h2>
      <div class="kpis">
        <div class="kpi"><div class="n">{{ stats.studentCount || 0 }}</div><div class="l">求职者账号</div></div>
        <div class="kpi"><div class="n">{{ stats.companyCount || 0 }}</div><div class="l">企业账号</div></div>
        <div class="kpi"><div class="n">{{ stats.bannedCount || 0 }}</div><div class="l">已封禁</div></div>
        <div class="kpi"><div class="n">{{ stats.publishedJobs || 0 }}</div><div class="l">在招岗位</div></div>
        <div class="kpi"><div class="n" style="color:var(--warn);">{{ stats.pendingAudits || 0 }}</div><div class="l">待审核</div></div>
        <div class="kpi"><div class="n">{{ stats.totalApplies || 0 }}</div><div class="l">投递总数</div></div>
        <div class="kpi"><div class="n">{{ stats.todayApplies || 0 }}</div><div class="l">今日投递</div></div>
        <div class="kpi"><div class="n">{{ stats.messages || 0 }}</div><div class="l">消息总数</div></div>
      </div>

      <div style="display:flex;gap:14px;flex-wrap:wrap;margin-top:6px;">
        <div class="card" style="flex:1;min-width:280px;padding:14px;">
          <div style="font-size:12px;color:var(--muted);margin-bottom:6px;">网站访问量（近 7 天）</div>
          <div ref="visitEl" class="chart"></div>
          <div v-if="!visitTrend.length" class="empty"><span>暂无访问数据</span></div>
        </div>
        <div class="card" style="flex:1;min-width:280px;padding:14px;">
          <div style="font-size:12px;color:var(--muted);margin-bottom:6px;">AI 调用次数（近 7 天）</div>
          <div ref="perfEl" class="chart"></div>
          <div v-if="!perfTrend.length" class="empty"><span>暂无调用数据</span></div>
          <div v-else style="font-size:11px;color:var(--muted);margin-top:6px;">绿色柱为当日 AI 调用次数（含 ASR/TTS/简历/面试等场景），柱下挂成功率和平均耗时由日志记录。</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/request'
import { useUserStore } from '@/stores/user'
import { renderBarChart } from '@/utils/charts'

const userStore = useUserStore()

const stats = ref<any>({})
const visitTrend = ref<any[]>([])
const perfTrend = ref<any[]>([])
const visitEl = ref<HTMLElement | null>(null)
const perfEl = ref<HTMLElement | null>(null)

async function load() {
  if (!userStore.token) return
  try {
    // 账号/岗位/投递统计取 market 管理端聚合接口，访问与 AI 趋势取看板接口
    const [s, d] = await Promise.all([
      http.get('/market/admin/stats'),
      http.get('/admin/dashboard')
    ])
    stats.value = (s as any) || {}
    visitTrend.value = ((d as any) && (d as any).visitTrend) || []
    perfTrend.value = ((d as any) && (d as any).perfTrend) || []
    await nextTick()
    renderBarChart(visitEl.value, visitTrend.value, 'day', 'count', '访问 ', 'bar')
    renderBarChart(perfEl.value, perfTrend.value, 'day', 'calls', '调用 ', 'perf-bar')
  } catch (e: any) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  load()
})
defineExpose({ refresh: load })
</script>
