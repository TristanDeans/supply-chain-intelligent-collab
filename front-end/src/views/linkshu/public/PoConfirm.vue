<template>
  <div class="public-page">
    <div class="public-card" v-loading="loading">
      <div class="public-header">
        <h1>采购订单确认</h1>
        <p>请在确认截止前完成接受、拒绝或申请改期</p>
      </div>

      <template v-if="data">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="订单号">{{ data.poNo }}</el-descriptions-item>
          <el-descriptions-item label="供应商">{{ data.supplierName }}</el-descriptions-item>
          <el-descriptions-item label="订单状态">
            <el-tag size="small" :type="dictType(ORDER_STATUS, data.status)">{{ dictLabel(ORDER_STATUS, data.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="订单金额">{{ money(data.totalAmount) }} 元</el-descriptions-item>
          <el-descriptions-item label="确认截止">{{ datetime(data.confirmDeadline) }}</el-descriptions-item>
          <el-descriptions-item label="期望交期">{{ date(data.expectedDeliveryDate) }}</el-descriptions-item>
          <el-descriptions-item label="付款条件">{{ data.paymentTerms || '-' }}</el-descriptions-item>
          <el-descriptions-item label="收货地址">{{ data.shipToAddress || '-' }}</el-descriptions-item>
        </el-descriptions>

        <el-alert
          v-if="data.rejectReason"
          type="error"
          :closable="false"
          style="margin-top: 12px"
          :title="`拒绝原因：${data.rejectReason}`"
        />
        <el-alert
          v-if="data.closeReason"
          type="info"
          :closable="false"
          style="margin-top: 12px"
          :title="`关闭原因：${data.closeReason}`"
        />

        <div class="section-title">订单明细</div>
        <el-table :data="data.items || []" border size="small">
          <el-table-column prop="materialName" label="物料" min-width="150" />
          <el-table-column prop="spec" label="规格" min-width="120" />
          <el-table-column label="数量" width="100">
            <template #default="{ row }">{{ qty(row.quantity) }}</template>
          </el-table-column>
          <el-table-column prop="unit" label="单位" width="70" />
          <el-table-column label="单价" width="100">
            <template #default="{ row }">{{ money(row.unitPrice) }}</template>
          </el-table-column>
          <el-table-column label="小计" width="120">
            <template #default="{ row }">{{ money(row.lineTotal) }}</template>
          </el-table-column>
        </el-table>

        <template v-if="data.canConfirm">
          <div class="step-actions">
            <el-button size="large" @click="openReschedule">申请改期</el-button>
            <el-button size="large" type="danger" plain @click="handleReject">拒绝</el-button>
            <el-button size="large" type="success" :loading="acting" @click="handleAccept">接受订单</el-button>
          </div>
        </template>
        <el-alert
          v-else
          type="warning"
          :closable="false"
          style="margin-top: 16px"
          :title="expiredHint"
        />
      </template>

      <el-result v-else-if="errorText" icon="warning" title="无法打开订单页" :sub-title="errorText" />
    </div>

    <el-dialog v-model="rescheduleVisible" title="申请改期" width="440px">
      <el-form label-width="90px">
        <el-form-item label="期望日期">
          <el-date-picker v-model="rescheduleForm.expectedDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="改期原因">
          <el-input v-model="rescheduleForm.reason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rescheduleVisible = false">取消</el-button>
        <el-button type="primary" :loading="acting" @click="submitReschedule">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  acceptPublicOrder,
  rejectPublicOrder,
  reschedulePublicOrder,
  viewPublicOrder
} from '@/api/linkshu/public'
import { ORDER_STATUS, dictLabel, dictType } from '@/utils/dict'
import { date, datetime, money, qty } from '@/utils/format'

const route = useRoute()
const token = route.params.token

const data = ref(null)
const loading = ref(false)
const acting = ref(false)
const errorText = ref('')

const rescheduleVisible = ref(false)
const rescheduleForm = reactive({ expectedDate: '', reason: '' })

const expiredHint = computed(() => {
  if (data.value?.expired) return '确认已超时，链接已失效，请联系采购员重新发送订单'
  if (data.value?.status === 'ACCEPTED') return '订单已接受，无需再次操作'
  if (data.value?.status === 'REJECTED') return '订单已拒绝'
  if (data.value?.status === 'EXPIRED') return '订单已超时作废'
  if (data.value?.status === 'CLOSED') return '订单已被采购方关闭'
  return '当前订单状态不可操作'
})

async function load() {
  loading.value = true
  try {
    data.value = await viewPublicOrder(token)
  } catch (e) {
    errorText.value = e.message || '链接无效或已过期'
  } finally {
    loading.value = false
  }
}

async function handleAccept() {
  await ElMessageBox.confirm('确认接受该采购订单？', '接受订单', { type: 'warning' })
  acting.value = true
  try {
    await acceptPublicOrder(token)
    ElMessage.success('已接受订单')
    await load()
  } finally {
    acting.value = false
  }
}

async function handleReject() {
  const { value } = await ElMessageBox.prompt('请填写拒绝原因：', '拒绝订单', {
    inputValidator: (input) => (input ? true : '必须填写拒绝原因')
  })
  acting.value = true
  try {
    await rejectPublicOrder(token, value)
    ElMessage.success('已拒绝订单')
    await load()
  } finally {
    acting.value = false
  }
}

function openReschedule() {
  rescheduleForm.expectedDate = ''
  rescheduleForm.reason = ''
  rescheduleVisible.value = true
}

async function submitReschedule() {
  if (!rescheduleForm.expectedDate || !rescheduleForm.reason) {
    ElMessage.warning('请填写期望日期和改期原因')
    return
  }
  acting.value = true
  try {
    await reschedulePublicOrder(token, rescheduleForm.expectedDate, rescheduleForm.reason)
    ElMessage.success('改期申请已提交')
    rescheduleVisible.value = false
  } finally {
    acting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.step-actions {
  margin-top: 22px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
