<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="到货单号 / 订单号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div style="flex: 1"></div>
        <el-button type="primary" :icon="Plus" @click="openCreate">登记到货</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="receiptNo" label="到货单号" width="190" />
        <el-table-column prop="poNo" label="订单号" width="190" />
        <el-table-column prop="supplierName" label="供应商" min-width="170" show-overflow-tooltip />
        <el-table-column label="到货时间" width="170">
          <template #default="{ row }">{{ datetime(row.arrivalAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(RECEIPT_STATUS, row.status)">
              {{ dictLabel(RECEIPT_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/receipts/${row.id}`)">详情</el-button>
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

    <el-dialog v-model="createVisible" title="登记到货" width="820px">
      <el-form label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="采购订单">
              <el-select v-model="form.poId" filterable placeholder="选择待收货订单" style="width: 100%" @change="loadOrderItems">
                <el-option
                  v-for="order in orderOptions"
                  :key="order.id"
                  :label="`${order.poNo} · ${order.supplierName || ''}`"
                  :value="order.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="到货时间">
              <el-date-picker
                v-model="form.arrivalAt"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="默认当前时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-table :data="form.items" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" width="110" />
        <el-table-column label="订购/已收" width="110">
          <template #default="{ row }">{{ qty(row.quantity) }} / {{ qty(row.receivedQty) }}</template>
        </el-table-column>
        <el-table-column label="实收" width="120">
          <template #default="{ row }"><el-input v-model="row.receivedQtyInput" placeholder="实收数量" /></template>
        </el-table-column>
        <el-table-column label="合格" width="120">
          <template #default="{ row }"><el-input v-model="row.qualifiedQty" placeholder="合格数量" /></template>
        </el-table-column>
        <el-table-column label="不合格" width="110">
          <template #default="{ row }"><el-input v-model="row.unqualifiedQty" placeholder="不合格" /></template>
        </el-table-column>
        <el-table-column label="不合格原因" min-width="150">
          <template #default="{ row }"><el-input v-model="row.unqualifiedReason" /></template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">登记</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { createReceipt, pageReceipts } from '@/api/linkshu/receipt'
import { getOrder, pageOrders } from '@/api/linkshu/order'
import { RECEIPT_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { datetime, qty } from '@/utils/format'

const router = useRouter()
const query = reactive({ keyword: '', status: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusOptions = dictOptions(RECEIPT_STATUS)

const createVisible = ref(false)
const saving = ref(false)
const orderOptions = ref([])
const form = reactive({ poId: '', arrivalAt: '', remark: '', items: [] })

async function load() {
  loading.value = true
  try {
    const data = await pageReceipts(query)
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

async function openCreate() {
  const data = await pageOrders({
    currentPage: 1,
    pageSize: 100,
    status: 'SENT,ACCEPTED,PARTIALLY_RECEIVED'
  })
  orderOptions.value = data.datas || []
  form.poId = ''
  form.arrivalAt = ''
  form.remark = ''
  form.items = []
  createVisible.value = true
}

async function loadOrderItems(poId) {
  if (!poId) return
  const data = await getOrder(poId)
  form.items = (data.items || []).map((item) => ({
    poItemId: item.id,
    materialName: item.materialName,
    spec: item.spec,
    unit: item.unit,
    quantity: item.quantity,
    receivedQty: item.receivedQty,
    receivedQtyInput: '',
    qualifiedQty: '',
    unqualifiedQty: '',
    unqualifiedReason: ''
  }))
}

async function submitCreate() {
  if (!form.poId) {
    ElMessage.warning('请选择采购订单')
    return
  }
  const items = form.items.filter((item) => Number(item.receivedQtyInput) > 0)
  if (!items.length) {
    ElMessage.warning('请至少填写一行的实收数量')
    return
  }
  const invalid = items.some((item) => item.qualifiedQty === '' || item.unqualifiedQty === '')
  if (invalid) {
    ElMessage.warning('请为每个到货行填写合格与不合格数量')
    return
  }
  saving.value = true
  try {
    await createReceipt({
      poId: form.poId,
      arrivalAt: form.arrivalAt || null,
      remark: form.remark,
      items: items.map((item) => ({
        poItemId: item.poItemId,
        receivedQty: item.receivedQtyInput,
        qualifiedQty: item.qualifiedQty,
        unqualifiedQty: item.unqualifiedQty,
        unqualifiedReason: item.unqualifiedReason
      }))
    })
    ElMessage.success('到货已登记')
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
