<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="order">
      <div class="detail-head">
        <div>
          <span class="page-title">{{ order.poNo }}</span>
          <el-tag :type="dictType(ORDER_STATUS, order.status)">{{ dictLabel(ORDER_STATUS, order.status) }}</el-tag>
          <el-tag :type="dictType(ORDER_SOURCE, order.source)" style="margin-left: 6px">
            {{ dictLabel(ORDER_SOURCE, order.source) }}
          </el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button v-if="order.status === 'DRAFT' && auth.hasPerm('po:send')" type="primary" @click="handleSend">发送订单</el-button>
          <el-button
            v-if="order.status === 'PENDING_APPROVAL' && auth.hasPerm('evaluation:confirm')"
            type="warning"
            @click="handleApprove"
          >二次确认并发送</el-button>
          <el-button
            v-if="order.status === 'EXPIRED' && auth.hasPerm('po:send')"
            type="warning"
            @click="handleFallback"
          >发送替补</el-button>
          <el-button v-if="auth.hasPerm('receipt:confirm') && ['SENT', 'ACCEPTED', 'PARTIALLY_RECEIVED'].includes(order.status)" @click="router.push('/app/receipts')">
            登记到货
          </el-button>
          <el-button
            v-if="['SENT', 'DRAFT', 'PENDING_APPROVAL', 'ACCEPTED'].includes(order.status) && auth.hasPerm('po:send')"
            type="danger"
            plain
            @click="handleClose"
          >关闭订单</el-button>
        </div>
      </div>

      <el-descriptions :column="4" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="供应商">{{ order.supplierName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="总金额">{{ money(order.totalAmount) }} {{ order.currency || 'CNY' }}</el-descriptions-item>
        <el-descriptions-item label="付款条件">{{ order.paymentTerms || '-' }}</el-descriptions-item>
        <el-descriptions-item label="期望交期">{{ date(order.expectedDeliveryDate) }}</el-descriptions-item>
        <el-descriptions-item label="发送时间">{{ datetime(order.sentAt) }}</el-descriptions-item>
        <el-descriptions-item label="确认截止">{{ datetime(order.confirmDeadline) }}</el-descriptions-item>
        <el-descriptions-item label="剩余时间">
          <span v-if="order.status === 'SENT'" :class="{ 'text-danger': liveCountdown === '已超时' }">{{ liveCountdown }}</span>
          <span v-else class="muted">-</span>
        </el-descriptions-item>
        <el-descriptions-item label="替补轮次">{{ order.fallbackRank || 0 }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="2">{{ shipToText }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ datetime(order.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="拒绝原因">{{ order.rejectReason || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="order.closeReason" label="关闭原因" :span="4">{{ order.closeReason }}</el-descriptions-item>
      </el-descriptions>

      <el-alert
        v-if="order.status === 'EXPIRED' && fallbackSuggestion"
        type="warning"
        :closable="false"
        style="margin-top: 12px"
        :title="fallbackSuggestion.canFallback
          ? `替补建议：${fallbackSuggestion.supplierName}（第 ${fallbackSuggestion.rank} 名，${money(fallbackSuggestion.score, 1)} 分）`
          : fallbackSuggestion.reason || '暂无可替补供应商'"
      />

      <div class="section-title">订单明细</div>
      <el-table :data="items" border size="small">
        <el-table-column prop="lineNo" label="#" width="50" />
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" min-width="120" />
        <el-table-column label="数量" width="100">
          <template #default="{ row }">{{ qty(row.quantity) }}</template>
        </el-table-column>
        <el-table-column prop="unit" label="单位" width="70" />
        <el-table-column label="单价" width="100">
          <template #default="{ row }">{{ money(row.unitPrice) }}</template>
        </el-table-column>
        <el-table-column label="行小计" width="110">
          <template #default="{ row }">{{ money(row.lineTotal) }}</template>
        </el-table-column>
        <el-table-column label="已收 / 合格" width="120">
          <template #default="{ row }">{{ qty(row.receivedQty) }} / {{ qty(row.qualifiedQty) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'CLOSED' ? 'success' : row.status === 'PARTIAL' ? 'warning' : 'info'">
              {{ row.status === 'CLOSED' ? '已齐' : row.status === 'PARTIAL' ? '部分' : '未齐' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-row :gutter="16">
        <el-col :span="12">
          <div class="section-title">替补链</div>
          <el-table :data="chain" border size="small">
            <el-table-column prop="poNo" label="订单号" width="170" />
            <el-table-column prop="supplierName" label="供应商" min-width="140" show-overflow-tooltip />
            <el-table-column label="轮次" width="70">
              <template #default="{ row }">{{ row.fallbackRank || 0 }}</template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="dictType(ORDER_STATUS, row.status)">{{ dictLabel(ORDER_STATUS, row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="70">
              <template #default="{ row }">
                <el-button v-if="String(row.id) !== String(order.id)" link type="primary" @click="router.push(`/app/orders/${row.id}`)">查看</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
        <el-col :span="12">
          <div class="section-title">时间线</div>
          <el-timeline style="max-height: 320px; overflow-y: auto; padding-right: 8px">
            <el-timeline-item
              v-for="(item, index) in timeline"
              :key="index"
              :timestamp="datetime(item.createdAt)"
              placement="top"
            >
              <div class="timeline-title">{{ item.actionText || item.action }}</div>
              <div class="muted">{{ item.detail }} <span v-if="item.username">· {{ item.username }}</span></div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-if="!timeline.length" description="暂无记录" :image-size="60" />
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  approveOrder,
  closeOrder,
  getOrder,
  sendFallbackOrder,
  sendOrder
} from '@/api/linkshu/order'
import { useAuthStore } from '@/stores/auth'
import { ORDER_SOURCE, ORDER_STATUS, dictLabel, dictType } from '@/utils/dict'
import { countdown, date, datetime, money, parseJson, qty } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const order = ref(null)
const items = ref([])
const timeline = ref([])
const chain = ref([])
const fallbackSuggestion = ref(null)
const loading = ref(false)
const now = ref(Date.now())
let timer = null

const liveCountdown = computed(() => {
  now.value
  return countdown(order.value?.confirmDeadline)
})

const shipToText = computed(() => {
  const data = parseJson(order.value?.shipTo, null)
  if (!data) return '-'
  if (typeof data === 'string') return data
  return data.address || data.deliveryAddress || JSON.stringify(data)
})

async function load() {
  loading.value = true
  try {
    const data = await getOrder(route.params.id)
    order.value = data.order
    items.value = data.items || []
    timeline.value = data.timeline || []
    chain.value = data.chain || []
    fallbackSuggestion.value = data.fallbackSuggestion && Object.keys(data.fallbackSuggestion).length ? data.fallbackSuggestion : null
  } finally {
    loading.value = false
  }
}

async function handleSend() {
  await ElMessageBox.confirm('确定发送该订单？金额 ≥ 5 万或新供应商首单会转二次确认。', '发送订单', { type: 'warning' })
  await sendOrder(order.value.id)
  ElMessage.success('已发送（或已转二次确认）')
  load()
}

async function handleApprove() {
  await ElMessageBox.confirm('确认通过二次确认并发送订单？', '二次确认', { type: 'warning' })
  await approveOrder(order.value.id)
  ElMessage.success('已确认并发送')
  load()
}

async function handleFallback() {
  await ElMessageBox.confirm('按评估排名生成下一家供应商的替补订单？', '发送替补', { type: 'warning' })
  const newId = await sendFallbackOrder(order.value.id)
  ElMessage.success('替补订单已生成')
  router.push(`/app/orders/${newId}`)
}

async function handleClose() {
  const { value } = await ElMessageBox.prompt('请填写关闭原因：', '关闭订单', {
    inputValidator: (input) => (input ? true : '必须填写关闭原因')
  })
  await closeOrder(order.value.id, value)
  ElMessage.success('订单已关闭')
  load()
}

onMounted(() => {
  load()
  timer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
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
  flex-wrap: wrap;
}

.timeline-title {
  font-weight: 600;
  font-size: 13px;
}

.text-danger {
  color: var(--el-color-danger);
}
</style>
