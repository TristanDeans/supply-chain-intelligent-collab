<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="demand">
      <div class="detail-head">
        <div>
          <span class="page-title">{{ demand.title }}</span>
          <el-tag :type="dictType(DEMAND_STATUS, demand.status)">{{ dictLabel(DEMAND_STATUS, demand.status) }}</el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button
            v-if="auth.hasPerm('demand:create') && demand.status === 'DRAFT'"
            :loading="parsing"
            @click="handleParse"
          >
            AI 解析
          </el-button>
          <el-button
            v-if="auth.hasPerm('evaluation:run') && ['DRAFT', 'PARSED'].includes(demand.status)"
            type="primary"
            @click="startVisible = true"
          >
            启动 AI 采购
          </el-button>
          <el-button
            v-if="auth.hasPerm('demand:create') && !['ORDERED', 'CANCELLED'].includes(demand.status)"
            type="warning"
            plain
            @click="handleCancel"
          >
            取消需求
          </el-button>
          <el-button v-if="auth.hasPerm('demand:create') && demand.status === 'DRAFT'" type="danger" plain @click="handleDelete">
            删除
          </el-button>
        </div>
      </div>

      <el-descriptions :column="3" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="需求单号">{{ demand.demandNo }}</el-descriptions-item>
        <el-descriptions-item label="期望交期">{{ date(demand.expectedDeliveryDate) }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ datetime(demand.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="3">{{ demand.deliveryAddress || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">需求原文</div>
      <div class="pre-wrap raw-box">{{ demand.rawText || '（未填写原文）' }}</div>

      <div class="section-title">结构化明细</div>
      <el-table :data="demand.items || []" border size="small">
        <el-table-column prop="lineNo" label="#" width="50" />
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" min-width="120" />
        <el-table-column label="数量" width="100">
          <template #default="{ row }">{{ qty(row.quantity) }}</template>
        </el-table-column>
        <el-table-column prop="unit" label="单位" width="70" />
        <el-table-column label="目标单价" width="110">
          <template #default="{ row }">{{ row.targetPrice ? money(row.targetPrice) : '-' }}</template>
        </el-table-column>
        <el-table-column label="期望交期" width="110">
          <template #default="{ row }">{{ date(row.expectedDeliveryDate) }}</template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 10px" v-if="auth.hasPerm('demand:create') && demand.status === 'DRAFT'">
        <el-button size="small" @click="openItemDialog">编辑明细</el-button>
      </div>

      <div class="section-title">评估记录</div>
      <el-table :data="runs" border size="small">
        <el-table-column prop="demandNo" label="需求单号" width="180" />
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(RUN_STATUS, row.status)">{{ dictLabel(RUN_STATUS, row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开始时间" width="160">
          <template #default="{ row }">{{ datetime(row.startedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="说明" min-width="160">
          <template #default="{ row }">{{ row.errorMsg || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/agent/${row.id}`)">查看流程</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="section-title">关联询价</div>
      <el-table :data="inquiries" border size="small">
        <el-table-column prop="inquiryNo" label="询价单号" width="185" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(INQUIRY_STATUS, row.status)">{{ dictLabel(INQUIRY_STATUS, row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报价截止" width="160">
          <template #default="{ row }">{{ datetime(row.deadline) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/inquiries/${row.id}`)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="startVisible" title="启动 AI 采购" width="460px">
      <el-form label-width="110px">
        <el-form-item label="报价截止">
          <el-input-number v-model="deadlineHours" :min="1" :max="168" />
          <span class="muted" style="margin-left: 8px">小时</span>
        </el-form-item>
      </el-form>
      <div class="muted">AI 会自动解析需求、找候选供应商、校验资质并发送询价邮件，报价到齐或超时后自动比价并给出建议。</div>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="starting" @click="handleStart">{{ starting ? 'AI 正在找源并发询价…' : '启动 AI 采购' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="itemVisible" title="编辑需求明细" width="860px">
      <el-button size="small" type="primary" plain @click="addItem">新增一行</el-button>
      <el-table :data="editItems" border size="small" style="margin-top: 10px">
        <el-table-column label="物料" min-width="180">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择物料"
              style="width: 100%"
              @change="(value) => onMaterialChange(row, value)"
            >
              <el-option v-for="m in materials" :key="m.id" :label="`${m.name} ${m.spec || ''}`" :value="m.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="规格" width="150">
          <template #default="{ row }"><el-input v-model="row.spec" /></template>
        </el-table-column>
        <el-table-column label="数量" width="120">
          <template #default="{ row }"><el-input v-model="row.quantity" /></template>
        </el-table-column>
        <el-table-column label="单位" width="80">
          <template #default="{ row }"><el-input v-model="row.unit" /></template>
        </el-table-column>
        <el-table-column label="目标单价" width="120">
          <template #default="{ row }"><el-input v-model="row.targetPrice" /></template>
        </el-table-column>
        <el-table-column label="期望交期" width="150">
          <template #default="{ row }">
            <el-date-picker v-model="row.expectedDeliveryDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="editItems.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="itemVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingItems" @click="saveItems">保存明细</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="parseResultVisible" title="AI 解析结果" width="620px">
      <el-alert v-if="parseResult?.needClarification" type="warning" :closable="false" title="需要澄清以下问题" show-icon />
      <ul v-if="parseResult?.questions?.length" style="margin: 10px 0 0 18px">
        <li v-for="(q, index) in parseResult.questions" :key="index">{{ q }}</li>
      </ul>
      <p class="pre-wrap" style="margin-top: 12px">{{ parseResult?.summary }}</p>
      <template #footer>
        <el-button type="primary" @click="parseResultVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { cancelDemand, deleteDemand, getDemand, parseDemand, updateDemandItems } from '@/api/linkshu/demand'
import { pageEvaluations } from '@/api/linkshu/evaluation'
import { pageInquiries } from '@/api/linkshu/inquiry'
import { listAllMaterials } from '@/api/linkshu/catalog'
import { startAgent } from '@/api/linkshu/agent'
import { useAuthStore } from '@/stores/auth'
import { DEMAND_STATUS, INQUIRY_STATUS, RUN_STATUS, dictLabel, dictType } from '@/utils/dict'
import { date, datetime, money, qty } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const demandId = computed(() => route.params.id)

const demand = ref(null)
const runs = ref([])
const inquiries = ref([])
const loading = ref(false)
const parsing = ref(false)

const startVisible = ref(false)
const deadlineHours = ref(72)
const starting = ref(false)

const itemVisible = ref(false)
const editItems = ref([])
const materials = ref([])
const savingItems = ref(false)

const parseResult = ref(null)
const parseResultVisible = ref(false)

async function load() {
  loading.value = true
  try {
    demand.value = await getDemand(demandId.value)
  } finally {
    loading.value = false
  }
  const [runRes, inquiryRes] = await Promise.allSettled([
    pageEvaluations({ demandId: demandId.value, currentPage: 1, pageSize: 10 }),
    pageInquiries({ demandId: demandId.value, currentPage: 1, pageSize: 10 })
  ])
  runs.value = runRes.status === 'fulfilled' ? runRes.value.datas || [] : []
  inquiries.value = inquiryRes.status === 'fulfilled' ? inquiryRes.value.datas || [] : []
}

async function handleParse() {
  parsing.value = true
  try {
    const result = await parseDemand(demandId.value)
    parseResult.value = result
    parseResultVisible.value = true
    await load()
  } finally {
    parsing.value = false
  }
}

async function handleStart() {
  starting.value = true
  try {
    const started = await startAgent(demandId.value, { deadlineHours: deadlineHours.value })
    startVisible.value = false
    ElMessage.success('AI 采购已启动')
    router.push(`/app/agent/${started.runId}`)
  } finally {
    starting.value = false
  }
}

async function handleCancel() {
  await ElMessageBox.confirm('确定取消该需求吗？取消后不可恢复。', '提示', { type: 'warning' })
  await cancelDemand(demandId.value)
  ElMessage.success('已取消')
  load()
}

async function handleDelete() {
  await ElMessageBox.confirm('确定删除该草稿需求吗？', '提示', { type: 'warning' })
  await deleteDemand(demandId.value)
  ElMessage.success('已删除')
  router.push('/app/demands')
}

async function openItemDialog() {
  if (!materials.value.length) {
    materials.value = await listAllMaterials()
  }
  editItems.value = (demand.value.items || []).map((item) => ({ ...item }))
  itemVisible.value = true
}

function addItem() {
  editItems.value.push({ lineNo: editItems.value.length + 1, quantity: '', unit: '' })
}

function onMaterialChange(row, materialId) {
  const material = materials.value.find((item) => item.id === materialId)
  if (material) {
    row.materialCode = material.code
    row.materialName = material.name
    row.spec = material.spec
    row.unit = material.unit
  }
}

async function saveItems() {
  const payload = editItems.value.map((item, index) => ({
    ...item,
    lineNo: index + 1
  }))
  const invalid = payload.some((item) => !item.materialName || !item.quantity)
  if (invalid) {
    ElMessage.warning('请为每行选择物料并填写数量')
    return
  }
  savingItems.value = true
  try {
    await updateDemandItems(demandId.value, payload)
    ElMessage.success('明细已保存')
    itemVisible.value = false
    load()
  } finally {
    savingItems.value = false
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

.raw-box {
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  border-radius: 4px;
  padding: 12px;
  max-height: 220px;
  overflow-y: auto;
}
</style>
