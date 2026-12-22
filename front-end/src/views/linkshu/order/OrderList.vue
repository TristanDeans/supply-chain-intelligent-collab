<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="订单号" clearable style="width: 200px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.source" placeholder="全部来源" clearable style="width: 130px">
          <el-option v-for="item in sourceOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-checkbox v-model="query.todoOnly">只看待我处理</el-checkbox>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div style="flex: 1"></div>
        <el-button v-if="auth.hasPerm('po:create')" type="primary" :icon="Plus" @click="openCreate">代录 / 新建订单</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="poNo" label="订单号" width="190" />
        <el-table-column prop="supplierName" label="供应商" min-width="160" show-overflow-tooltip />
        <el-table-column label="来源" width="95">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(ORDER_SOURCE, row.source)">{{ dictLabel(ORDER_SOURCE, row.source) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(ORDER_STATUS, row.status)">{{ dictLabel(ORDER_STATUS, row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="确认倒计时" width="150">
          <template #default="{ row }">
            <span v-if="row.status === 'SENT'" :class="{ 'text-danger': remaining(row.confirmDeadline) === '已超时' }">
              {{ remaining(row.confirmDeadline) }}
            </span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="替补轮次" width="90">
          <template #default="{ row }">{{ row.fallbackRank || 0 }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/orders/${row.id}`)">详情</el-button>
            <el-button v-if="row.status === 'DRAFT' && auth.hasPerm('po:send')" link type="success" @click="handleSend(row)">
              发送
            </el-button>
            <el-button
              v-if="row.status === 'PENDING_APPROVAL' && auth.hasPerm('evaluation:confirm')"
              link
              type="warning"
              @click="handleApprove(row)"
            >二次确认</el-button>
            <el-button
              v-if="row.status === 'EXPIRED' && auth.hasPerm('po:send')"
              link
              type="warning"
              @click="handleFallback(row)"
            >发送替补</el-button>
            <el-button
              v-if="['SENT', 'DRAFT', 'PENDING_APPROVAL', 'ACCEPTED'].includes(row.status) && auth.hasPerm('po:send')"
              link
              type="danger"
              @click="handleClose(row)"
            >关闭</el-button>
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

    <el-dialog v-model="createVisible" title="代录电话单 / 手工建单" width="900px">
      <el-form label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="供应商">
              <el-select v-model="form.supplierId" filterable placeholder="选择供应商" style="width: 100%">
                <el-option v-for="s in suppliers" :key="s.id" :label="`${s.name}（${s.code}）`" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源">
              <el-radio-group v-model="form.source">
                <el-radio value="PHONE">电话单（直接生效）</el-radio>
                <el-radio value="MANUAL">手工草稿</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="收货仓库">
              <el-select v-model="form.warehouseId" placeholder="默认仓库" clearable style="width: 100%">
                <el-option v-for="w in warehouses" :key="w.id" :label="w.name" :value="w.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="期望交期">
              <el-date-picker v-model="form.expectedDeliveryDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="付款条件">
              <el-input v-model="form.paymentTerms" placeholder="如：月结 30 天" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="收货地址">
              <el-input v-model="form.deliveryAddress" placeholder="默认取仓库地址" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div style="margin-bottom: 8px">
        <el-button size="small" type="primary" plain @click="addItem">新增明细行</el-button>
      </div>
      <el-table :data="form.items" border size="small">
        <el-table-column label="物料" min-width="180">
          <template #default="{ row }">
            <el-select v-model="row.materialId" filterable placeholder="选择物料" style="width: 100%" @change="(v) => onMaterialChange(row, v)">
              <el-option v-for="m in materials" :key="m.id" :label="`${m.name} ${m.spec || ''}`" :value="m.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="规格" width="120">
          <template #default="{ row }"><el-input v-model="row.spec" /></template>
        </el-table-column>
        <el-table-column label="数量" width="100">
          <template #default="{ row }"><el-input v-model="row.quantity" /></template>
        </el-table-column>
        <el-table-column label="单位" width="80">
          <template #default="{ row }"><el-input v-model="row.unit" /></template>
        </el-table-column>
        <el-table-column label="单价" width="110">
          <template #default="{ row }"><el-input v-model="row.unitPrice" /></template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">创建订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  approveOrder,
  closeOrder,
  createOrder,
  pageOrders,
  sendFallbackOrder,
  sendOrder
} from '@/api/linkshu/order'
import { listAllSuppliers } from '@/api/linkshu/supplier'
import { listActiveWarehouses, listAllMaterials } from '@/api/linkshu/catalog'
import { useAuthStore } from '@/stores/auth'
import { ORDER_SOURCE, ORDER_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { countdown, datetime, money } from '@/utils/format'

const auth = useAuthStore()
const router = useRouter()

const query = reactive({ keyword: '', status: '', source: '', todoOnly: false, currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusOptions = dictOptions(ORDER_STATUS)
const sourceOptions = dictOptions(ORDER_SOURCE)

const createVisible = ref(false)
const saving = ref(false)
const suppliers = ref([])
const warehouses = ref([])
const materials = ref([])
const form = reactive({
  supplierId: '',
  source: 'PHONE',
  warehouseId: '',
  expectedDeliveryDate: '',
  paymentTerms: '月结 30 天',
  deliveryAddress: '',
  items: []
})

function remaining(deadline) {
  return countdown(deadline)
}

async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (!params.status) delete params.status
    if (!params.source) delete params.source
    if (!params.todoOnly) delete params.todoOnly
    const data = await pageOrders(params)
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
  query.source = ''
  query.todoOnly = false
  query.currentPage = 1
  load()
}

async function handleSend(row) {
  await ElMessageBox.confirm(`确定发送订单 ${row.poNo}？金额较大或新供应商首单会转二次确认。`, '发送订单', { type: 'warning' })
  await sendOrder(row.id)
  ElMessage.success('订单已发送')
  load()
}

async function handleApprove(row) {
  await ElMessageBox.confirm(`确认通过订单 ${row.poNo} 的二次确认并发送？`, '二次确认', { type: 'warning' })
  await approveOrder(row.id)
  ElMessage.success('已确认并发送')
  load()
}

async function handleFallback(row) {
  await ElMessageBox.confirm('将按评估排名生成下一家供应商的替补订单，确定继续？', '发送替补', { type: 'warning' })
  const newId = await sendFallbackOrder(row.id)
  ElMessage.success('替补订单已生成')
  router.push(`/app/orders/${newId}`)
}

async function handleClose(row) {
  const { value } = await ElMessageBox.prompt('请填写关闭原因：', `关闭订单 ${row.poNo}`, {
    inputValidator: (input) => (input ? true : '必须填写关闭原因')
  })
  await closeOrder(row.id, value)
  ElMessage.success('订单已关闭')
  load()
}

async function openCreate() {
  if (!suppliers.value.length) suppliers.value = await listAllSuppliers()
  if (!warehouses.value.length) warehouses.value = await listActiveWarehouses()
  if (!materials.value.length) materials.value = await listAllMaterials()
  form.supplierId = ''
  form.source = 'PHONE'
  form.warehouseId = ''
  form.expectedDeliveryDate = ''
  form.paymentTerms = '月结 30 天'
  form.deliveryAddress = ''
  form.items = [{}]
  createVisible.value = true
}

function addItem() {
  form.items.push({})
}

function onMaterialChange(row, materialId) {
  const material = materials.value.find((item) => item.id === materialId)
  if (material) {
    row.materialName = material.name
    row.spec = material.spec
    row.unit = material.unit
  }
}

async function submitCreate() {
  if (!form.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  const items = form.items.filter((item) => item.materialName && item.quantity && item.unitPrice)
  if (!items.length) {
    ElMessage.warning('请至少填写一行完整的明细（物料、数量、单价）')
    return
  }
  saving.value = true
  try {
    const id = await createOrder({
      supplierId: form.supplierId,
      source: form.source,
      warehouseId: form.warehouseId || null,
      expectedDeliveryDate: form.expectedDeliveryDate || null,
      paymentTerms: form.paymentTerms,
      deliveryAddress: form.deliveryAddress,
      items: items.map((item) => ({
        materialId: item.materialId,
        materialName: item.materialName,
        spec: item.spec,
        unit: item.unit,
        quantity: item.quantity,
        unitPrice: item.unitPrice
      }))
    })
    ElMessage.success('订单已创建')
    createVisible.value = false
    router.push(`/app/orders/${id}`)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.text-danger {
  color: var(--el-color-danger);
}
</style>
