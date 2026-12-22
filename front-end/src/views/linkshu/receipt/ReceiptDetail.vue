<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="receipt">
      <div class="detail-head">
        <div>
          <span class="page-title">{{ receipt.receiptNo }}</span>
          <el-tag :type="dictType(RECEIPT_STATUS, receipt.status)">{{ dictLabel(RECEIPT_STATUS, receipt.status) }}</el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button v-if="receipt.status !== 'STOCKED'" type="success" :loading="confirming" @click="handleConfirm">
            确认入库
          </el-button>
        </div>
      </div>

      <el-descriptions :column="4" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="采购订单">
          <el-button link type="primary" @click="router.push(`/app/orders/${receipt.poId}`)">{{ receipt.poNo || receipt.poId }}</el-button>
        </el-descriptions-item>
        <el-descriptions-item label="供应商">{{ receipt.supplierName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="到货时间">{{ datetime(receipt.arrivalAt) }}</el-descriptions-item>
        <el-descriptions-item label="登记时间">{{ datetime(receipt.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="4">{{ receipt.remark || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">到货明细</div>
      <el-table :data="items" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" width="110" />
        <el-table-column prop="unit" label="单位" width="70" />
        <el-table-column label="订购数量" width="100">
          <template #default="{ row }">{{ qty(row.orderedQty) }}</template>
        </el-table-column>
        <el-table-column label="订单已收" width="100">
          <template #default="{ row }">{{ qty(row.poReceivedQty) }}</template>
        </el-table-column>
        <el-table-column label="本次实收" width="100">
          <template #default="{ row }">{{ qty(row.receivedQty) }}</template>
        </el-table-column>
        <el-table-column label="合格" width="90">
          <template #default="{ row }">{{ qty(row.qualifiedQty) }}</template>
        </el-table-column>
        <el-table-column label="不合格" width="90">
          <template #default="{ row }">{{ qty(row.unqualifiedQty) }}</template>
        </el-table-column>
        <el-table-column prop="unqualifiedReason" label="不合格原因" min-width="160" />
      </el-table>

      <div class="muted" style="margin-top: 10px">
        确认入库后：合格数量记入在库、实收数量从在途扣减，订单进度推进并触发供应商履约分重算。
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { confirmReceipt, getReceipt } from '@/api/linkshu/receipt'
import { RECEIPT_STATUS, dictLabel, dictType } from '@/utils/dict'
import { datetime, qty } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const receipt = ref(null)
const items = ref([])
const loading = ref(false)
const confirming = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await getReceipt(route.params.id)
    receipt.value = data.receipt
    items.value = data.items || []
  } finally {
    loading.value = false
  }
}

async function handleConfirm() {
  await ElMessageBox.confirm('确认后将完成入库并更新库存与订单进度，确定继续？', '确认入库', { type: 'warning' })
  confirming.value = true
  try {
    await confirmReceipt(route.params.id)
    ElMessage.success('已确认入库')
    load()
  } finally {
    confirming.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.detail-head .page-title {
  margin-right: 10px;
}
</style>
