<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="run">
      <div class="detail-head">
        <div>
          <span class="page-title">AI 评估 · {{ run.demandNo || '需求 ' + run.demandId }}</span>
          <el-tag :type="dictType(RUN_STATUS, run.status)">{{ dictLabel(RUN_STATUS, run.status) }}</el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button @click="load">刷新</el-button>
          <el-button
            v-if="canConfirm"
            type="success"
            :loading="acting"
            @click="handleConfirm"
          >确认并生成订单</el-button>
          <el-button
            v-if="canConfirm"
            type="danger"
            plain
            :loading="acting"
            @click="handleReject"
          >驳回</el-button>
        </div>
      </div>

      <el-descriptions :column="3" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="需求">{{ run.demandTitle || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ datetime(run.startedAt) }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ datetime(run.finishedAt) }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ dictLabel(RUN_STATUS, run.status) }}</el-descriptions-item>
        <el-descriptions-item label="Token 用量">{{ run.tokenUsage || '-' }}</el-descriptions-item>
        <el-descriptions-item label="错误">{{ run.errorMsg || '-' }}</el-descriptions-item>
      </el-descriptions>

      <template v-if="ranking.length">
        <div class="section-title">排名与推荐</div>
        <el-table :data="ranking" border size="small">
          <el-table-column prop="rank" label="排名" width="70" />
          <el-table-column prop="supplierName" label="供应商" min-width="160" />
          <el-table-column label="总分" width="100">
            <template #default="{ row }">{{ money(row.score, 1) }}</template>
          </el-table-column>
          <el-table-column label="推荐" width="90">
            <template #default="{ row }">
              <el-tag v-if="String(row.supplierId) === String(result.recommendedSupplierId)" type="success" size="small">
                推荐
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="依据" min-width="240" show-overflow-tooltip />
        </el-table>

        <div class="section-title">风险提示</div>
        <div v-if="riskFlags.length">
          <el-tag v-for="(risk, index) in riskFlags" :key="index" type="warning" style="margin: 0 8px 8px 0">
            {{ risk }}
          </el-tag>
        </div>
        <div v-else class="muted">无风险提示</div>
      </template>

      <div class="section-title">六维评分明细</div>
      <el-collapse v-model="expandedSuppliers">
        <el-collapse-item v-for="group in scoreGroups" :key="group.supplierId" :name="String(group.supplierId)">
          <template #title>
            <span class="collapsed-title">
              {{ group.supplierName }}
              <el-tag size="small" type="info">加权总分 {{ money(group.total, 1) }}</el-tag>
            </span>
          </template>
          <el-table :data="group.rows" border size="small">
            <el-table-column label="维度" width="110">
              <template #default="{ row }">{{ dimensionText(row.dimension) }}</template>
            </el-table-column>
            <el-table-column label="权重" width="70">
              <template #default="{ row }">{{ row.weight }}%</template>
            </el-table-column>
            <el-table-column label="得分" width="70">
              <template #default="{ row }">{{ row.score }}</template>
            </el-table-column>
            <el-table-column prop="reason" label="打分依据" min-width="260" show-overflow-tooltip />
            <el-table-column prop="evidence" label="证据" min-width="160" show-overflow-tooltip />
          </el-table>
        </el-collapse-item>
      </el-collapse>
      <el-empty v-if="!scoreGroups.length" description="暂无评分" :image-size="70" />

      <div class="section-title">比选报告</div>
      <div class="pre-wrap report-box">{{ result?.reportMd || '报告生成中…' }}</div>

      <div class="section-title">执行日志</div>
      <el-table :data="logs" border size="small">
        <el-table-column prop="agentName" label="节点" width="200" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'SUCCESS' ? 'success' : row.status === 'FAILED' ? 'danger' : 'info'">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="80">
          <template #default="{ row }">{{ row.durationMs }}ms</template>
        </el-table-column>
        <el-table-column prop="inputSummary" label="输入摘要" min-width="180" show-overflow-tooltip />
        <el-table-column prop="outputSummary" label="输出摘要" min-width="180" show-overflow-tooltip />
        <el-table-column label="时间" width="150">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>

      <template v-if="poDraft">
        <div class="section-title">已生成订单草稿</div>
        <el-alert type="success" :closable="false">
          订单 {{ poDraft.poNo }} 已生成，金额 {{ money(poDraft.totalAmount) }} 元。
          <el-button link type="primary" @click="router.push(`/app/orders/${poDraft.id}`)">去订单详情</el-button>
        </el-alert>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { confirmEvaluation, getEvaluationDetail, rejectEvaluation } from '@/api/linkshu/evaluation'
import { RUN_STATUS, dictLabel, dictType } from '@/utils/dict'
import { datetime, money, parseJson } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const runId = route.params.runId

const run = ref(null)
const scores = ref([])
const result = ref(null)
const logs = ref([])
const poDraft = ref(null)
const loading = ref(false)
const acting = ref(false)
const expandedSuppliers = ref([])

const DIMENSIONS = {
  price: '价格',
  qualification: '资质',
  delivery: '交期',
  quality: '质量',
  history: '历史履约',
  risk: '风险'
}

const canConfirm = computed(() => run.value && run.value.status === 'WAITING_HUMAN')

const ranking = computed(() => parseJson(result.value?.ranking, []))

const riskFlags = computed(() => {
  const data = parseJson(result.value?.riskFlags, [])
  if (Array.isArray(data)) {
    return data.map((item) => (typeof item === 'string' ? item : item.message || JSON.stringify(item)))
  }
  return []
})

const scoreGroups = computed(() => {
  const map = new Map()
  scores.value.forEach((score) => {
    const key = String(score.supplierId)
    if (!map.has(key)) {
      map.set(key, { supplierId: key, supplierName: score.supplierName || `供应商 ${key}`, rows: [], total: 0 })
    }
    const group = map.get(key)
    group.rows.push(score)
    group.total += Number(score.score || 0) * Number(score.weight || 0) / 100
  })
  return Array.from(map.values()).sort((a, b) => b.total - a.total)
})

function dimensionText(dimension) {
  return DIMENSIONS[dimension] || dimension
}

async function load() {
  loading.value = true
  try {
    const data = await getEvaluationDetail(runId)
    run.value = data.run
    scores.value = data.scores || []
    result.value = data.result
    logs.value = data.logs || []
    poDraft.value = data.poDraft
    if (!expandedSuppliers.value.length && scoreGroups.value.length) {
      expandedSuppliers.value = [scoreGroups.value[0].supplierId]
    }
  } finally {
    loading.value = false
  }
}

async function handleConfirm() {
  const { value } = await ElMessageBox.prompt('确认后按推荐供应商生成采购订单草稿，可填写备注：', '人工确认', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    inputPlaceholder: '备注（可空）'
  })
  acting.value = true
  try {
    await confirmEvaluation(runId, value)
    ElMessage.success('已确认，订单草稿已生成')
    load()
  } finally {
    acting.value = false
  }
}

async function handleReject() {
  const { value } = await ElMessageBox.prompt('驳回后回到找候选环节重跑，请填写原因：', '驳回评估', {
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputValidator: (input) => (input ? true : '必须填写驳回原因')
  })
  acting.value = true
  try {
    await rejectEvaluation(runId, value)
    ElMessage.success('已驳回，评估将重新执行')
    load()
  } finally {
    acting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.detail-head .page-title {
  margin-right: 10px;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.collapsed-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
}

.report-box {
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  border-radius: 4px;
  padding: 14px;
  max-height: 400px;
  overflow-y: auto;
}
</style>
