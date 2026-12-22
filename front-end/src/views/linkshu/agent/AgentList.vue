<template>
  <div class="page agent-list-page">
    <div class="page-card hero-card">
      <div class="hero-left">
        <div class="hero-icon">
          <el-icon :size="26"><MagicStick /></el-icon>
        </div>
        <div>
          <h1 class="hero-title">AI 采购流程</h1>
          <p class="hero-sub">新建采购需求，AI 自动找源、发询价、比价并给出建议；你拍板后，AI 生成采购订单并发送邮件。</p>
        </div>
      </div>
      <div class="hero-actions">
        <el-button
          v-if="auth.hasPerm('evaluation:run')"
          size="large"
          :icon="ChatDotRound"
          @click="router.push('/app/agent-chat')"
        >AI 对话采购</el-button>
        <el-button
          v-if="auth.hasPerm('demand:create')"
          type="primary"
          size="large"
          :icon="Plus"
          @click="openCreate"
        >新建采购需求</el-button>
      </div>
    </div>

    <div class="page-card list-card">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="需求单号 / 标题"
          clearable
          style="width: 240px"
          :prefix-icon="Search"
          @keyup.enter="search"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px" @change="search">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div style="flex: 1"></div>
        <span v-if="liveRefreshing" class="live-tip"><span class="live-dot"></span>有流程进行中，自动刷新</span>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading" @row-click="goFlow" class="flow-table">
        <el-table-column label="采购需求" min-width="300">
          <template #default="{ row }">
            <div class="demand-cell">
              <div class="demand-title">{{ row.demandTitle || '未命名需求' }}</div>
              <div class="demand-no">{{ row.demandNo || row.demandId }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <el-tag size="small" effect="light" :type="dictType(RUN_STATUS, row.status)">
              {{ dictLabel(RUN_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前阶段" min-width="220">
          <template #default="{ row }">
            <div class="stage-cell">
              <span class="stage-index">{{ stageIndex(row.status) }}</span>
              <span>{{ stageText(row.status) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="开始时间" width="160">
          <template #default="{ row }">{{ datetime(row.startedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="最后更新" width="160">
          <template #default="{ row }">{{ datetime(row.updatedAt || row.finishedAt || row.startedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="goFlow(row)">
              {{ ['COMPLETED', 'FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(row.status) ? '查看流程' : '进入 AI 流程' }}
              <el-icon style="margin-left: 2px"><ArrowRight /></el-icon>
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.currentPage"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="createVisible" title="新建采购需求" width="660px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="100" placeholder="例如：12 月紧固件补货" />
        </el-form-item>
        <el-form-item label="需求原文">
          <el-input
            v-model="form.rawText"
            type="textarea"
            :rows="5"
            placeholder="直接写自然语言，例如：下个月要 500 个 6204 轴承，规格 20×47×14，15 天内到货，要能开专票"
          />
        </el-form-item>
        <el-form-item label="收货地址">
          <el-input v-model="form.deliveryAddress" placeholder="例如：四川省成都市高新区天府大道 100 号" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="期望交期">
              <el-date-picker
                v-model="form.expectedDeliveryDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报价截止">
              <el-select v-model="form.deadlineHours" style="width: 100%">
                <el-option :value="12" label="12 小时" />
                <el-option :value="24" label="24 小时" />
                <el-option :value="48" label="48 小时" />
                <el-option :value="72" label="72 小时" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div class="dialog-hint">启动后 AI 会解析需求 → 检索候选供应商 → 校验资质 → 发询价邮件，全程可在工作台查看。</div>
      <template #footer>
        <el-button :disabled="saving" @click="createVisible = false">取消</el-button>
        <el-button :disabled="saving" @click="submitCreate(false)">仅保存</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate(true)">
          {{ saving ? 'AI 正在解析需求并发起询价…' : '创建并启动 AI 采购' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, ChatDotRound, MagicStick, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { createDemand } from '@/api/linkshu/demand'
import { pageEvaluations } from '@/api/linkshu/evaluation'
import { startAgent } from '@/api/linkshu/agent'
import { useAuthStore } from '@/stores/auth'
import { RUN_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { datetime } from '@/utils/format'

const router = useRouter()
const auth = useAuthStore()

const query = reactive({ keyword: '', status: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const liveRefreshing = ref(false)
const statusOptions = dictOptions(RUN_STATUS)

const createVisible = ref(false)
const saving = ref(false)
const form = reactive({
  title: '',
  rawText: '',
  deliveryAddress: '',
  expectedDeliveryDate: '',
  deadlineHours: 72
})

const ACTIVE_STATUS = ['RUNNING', 'WAITING_QUOTES', 'WAITING_HUMAN']
let pollTimer = null

const hasActive = computed(() => rows.value.some((row) => ACTIVE_STATUS.includes(row.status)))

function stageIndex(status) {
  const map = {
    RUNNING: 1,
    WAITING_QUOTES: 2,
    WAITING_HUMAN: 3,
    COMPLETED: 4,
    FAILED: '!',
    NO_SUPPLIER: '!',
    NEED_MANUAL: '!',
    REJECTED: '↻'
  }
  return map[status] || 0
}

function stageText(status) {
  const map = {
    RUNNING: 'AI 正在解析需求、找候选供应商',
    WAITING_QUOTES: '已发出询价邮件，等待供应商报价',
    WAITING_HUMAN: '比选报告已生成，等待你的决策',
    COMPLETED: '已完成决策，订单与邮件已处理',
    FAILED: '流程执行失败，可查看日志',
    NO_SUPPLIER: '没有找到合格供应商',
    NEED_MANUAL: '需要人工介入处理',
    REJECTED: '已驳回，重新找源询价'
  }
  return map[status] || '处理中'
}

async function load(silent = false) {
  if (!silent) loading.value = true
  try {
    const data = await pageEvaluations(query)
    rows.value = data.datas || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.currentPage = 1
  load()
}

function reset() {
  query.keyword = ''
  query.status = ''
  query.currentPage = 1
  load()
}

function goFlow(row) {
  if (!row || !row.id) return
  router.push(`/app/agent/${row.id}`)
}

function openCreate() {
  form.title = ''
  form.rawText = ''
  form.deliveryAddress = ''
  form.expectedDeliveryDate = ''
  form.deadlineHours = 72
  createVisible.value = true
}

async function submitCreate(startNow = true) {
  if (!form.title) {
    ElMessage.warning('请填写标题')
    return
  }
  if (!form.rawText) {
    ElMessage.warning('请填写需求原文')
    return
  }
  saving.value = true
  try {
    const id = await createDemand({
      title: form.title,
      rawText: form.rawText,
      deliveryAddress: form.deliveryAddress,
      expectedDeliveryDate: form.expectedDeliveryDate || null
    })
    createVisible.value = false
    if (startNow) {
      ElMessage.success('需求已创建，AI 正在启动询价流程…')
      try {
        const started = await startAgent(id, { deadlineHours: form.deadlineHours })
        router.push(`/app/agent/${started.runId}`)
      } catch (e) {
        ElMessage.warning('需求已创建，但 AI 采购启动失败，已进入需求详情')
        router.push(`/app/demands/${id}`)
      }
    } else {
      ElMessage.success('需求已创建')
      router.push(`/app/demands/${id}`)
    }
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  load()
  pollTimer = setInterval(() => {
    if (hasActive.value) {
      liveRefreshing.value = true
      load(true).finally(() => {
        liveRefreshing.value = false
      })
    }
  }, 4000)
})

onBeforeUnmount(() => {
  if (pollTimer) clearInterval(pollTimer)
})
</script>

<style scoped>
.hero-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  padding: 22px 24px;
  background:
    radial-gradient(ellipse 40% 120% at 0% 0%, color-mix(in srgb, var(--el-color-primary) 12%, transparent), transparent 70%),
    var(--default-box-color);
}

.hero-left {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 280px;
  flex: 1;
}

.hero-icon {
  width: 54px;
  height: 54px;
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(135deg, var(--el-color-primary), var(--el-color-success));
  box-shadow: 0 8px 20px color-mix(in srgb, var(--el-color-primary) 32%, transparent);
  flex-shrink: 0;
}

.hero-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 700;
  color: var(--art-gray-900);
  line-height: 1.2;
}

.hero-sub {
  margin: 0;
  font-size: 13.5px;
  color: var(--art-gray-600);
  line-height: 1.6;
}

.list-card {
  margin-top: 16px;
}

.live-tip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--el-color-primary);
  margin-right: 8px;
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: pulse 1.2s infinite;
}

@keyframes pulse {
  0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--el-color-primary) 55%, transparent); }
  100% { box-shadow: 0 0 0 7px transparent; }
}

.flow-table :deep(.el-table__row) {
  cursor: pointer;
}

.demand-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.demand-title {
  font-weight: 600;
  font-size: 14px;
  color: var(--art-gray-900);
}

.demand-no {
  font-size: 12px;
  color: var(--art-gray-500);
}

.stage-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--art-gray-700);
  font-size: 13px;
}

.stage-index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-weight: 700;
  font-size: 12px;
  flex-shrink: 0;
}

.dialog-hint {
  margin: 0 0 4px 96px;
  font-size: 12.5px;
  color: var(--art-gray-500);
  line-height: 1.6;
}
</style>