<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="物料名称" clearable style="width: 200px" @keyup.enter="load" />
        <el-select v-model="query.warehouseId" placeholder="全部仓库" clearable style="width: 160px">
          <el-option v-for="w in warehouses" :key="w.id" :label="w.name" :value="w.id" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <div style="flex: 1"></div>
        <el-button v-if="auth.hasPerm('stock:adjust')" @click="handleRebuild">按流水重建库存</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="materialName" label="物料" min-width="180" />
        <el-table-column prop="warehouseName" label="仓库" width="140" />
        <el-table-column label="在库" width="110">
          <template #default="{ row }">
            <span :class="{ 'text-danger': Number(row.onHand) < 10 }">{{ qty(row.onHand) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="在途" width="110">
          <template #default="{ row }">{{ qty(row.inTransit) }}</template>
        </el-table-column>
        <el-table-column label="待检" width="110">
          <template #default="{ row }">{{ qty(row.pending) }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ datetime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openMovements(row)">流水</el-button>
            <el-button v-if="auth.hasPerm('stock:adjust')" link type="warning" @click="openAdjust(row)">调整</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!rows.length && !loading" description="暂无库存数据" :image-size="70" />
    </div>

    <el-drawer v-model="movementVisible" title="库存流水" size="820px">
      <div class="muted" style="margin-bottom: 10px">
        {{ movementTitle }} · 最近 100 条
      </div>
      <el-table :data="movements" border size="small" v-loading="movementLoading">
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="口径" width="80">
          <template #default="{ row }">{{ STOCK_BUCKET[row.stockBucket] || row.stockBucket }}</template>
        </el-table-column>
        <el-table-column prop="bizType" label="类型" width="80" />
        <el-table-column prop="sourceType" label="来源" width="120" />
        <el-table-column label="变动" width="100">
          <template #default="{ row }">
            <span :class="Number(row.qtyChange) >= 0 ? 'text-success' : 'text-danger'">{{ qty(row.qtyChange) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结存" width="100">
          <template #default="{ row }">{{ qty(row.balanceAfter) }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
      </el-table>
    </el-drawer>

    <el-dialog v-model="adjustVisible" title="手工调整库存" width="460px">
      <el-form label-width="90px">
        <el-form-item label="物料">{{ adjustRow?.materialName }}</el-form-item>
        <el-form-item label="仓库">{{ adjustRow?.warehouseName }}</el-form-item>
        <el-form-item label="口径">
          <el-select v-model="adjustForm.bucket" style="width: 100%">
            <el-option label="在库" value="ON_HAND" />
            <el-option label="在途" value="IN_TRANSIT" />
            <el-option label="待检" value="PENDING" />
          </el-select>
        </el-form-item>
        <el-form-item label="变动量">
          <el-input v-model="adjustForm.delta" placeholder="正数增加，负数减少" />
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="adjustForm.reason" type="textarea" :rows="2" placeholder="必填，记入审计日志" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjusting" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adjustStock, listMovements, listStock, rebuildStock } from '@/api/linkshu/stock'
import { listActiveWarehouses } from '@/api/linkshu/catalog'
import { useAuthStore } from '@/stores/auth'
import { STOCK_BUCKET } from '@/utils/dict'
import { datetime, qty } from '@/utils/format'

const auth = useAuthStore()

const query = reactive({ keyword: '', warehouseId: '' })
const rows = ref([])
const warehouses = ref([])
const loading = ref(false)

const movementVisible = ref(false)
const movementLoading = ref(false)
const movements = ref([])
const movementTitle = ref('')

const adjustVisible = ref(false)
const adjusting = ref(false)
const adjustRow = ref(null)
const adjustForm = reactive({ bucket: 'ON_HAND', delta: '', reason: '' })

async function load() {
  loading.value = true
  try {
    const params = {}
    if (query.keyword) params.keyword = query.keyword
    if (query.warehouseId) params.warehouseId = query.warehouseId
    rows.value = await listStock(params)
  } finally {
    loading.value = false
  }
}

async function openMovements(row) {
  movementVisible.value = true
  movementLoading.value = true
  movementTitle.value = `${row.materialName} · ${row.warehouseName}`
  try {
    movements.value = await listMovements({
      materialId: row.materialId,
      warehouseId: row.warehouseId,
      limit: 100
    })
  } finally {
    movementLoading.value = false
  }
}

function openAdjust(row) {
  adjustRow.value = row
  adjustForm.bucket = 'ON_HAND'
  adjustForm.delta = ''
  adjustForm.reason = ''
  adjustVisible.value = true
}

async function submitAdjust() {
  if (!adjustForm.delta) {
    ElMessage.warning('请填写变动量')
    return
  }
  if (!adjustForm.reason) {
    ElMessage.warning('请填写调整原因')
    return
  }
  adjusting.value = true
  try {
    await adjustStock({
      materialId: adjustRow.value.materialId,
      warehouseId: adjustRow.value.warehouseId,
      bucket: adjustForm.bucket,
      delta: adjustForm.delta,
      reason: adjustForm.reason
    })
    ElMessage.success('库存已调整')
    adjustVisible.value = false
    load()
  } finally {
    adjusting.value = false
  }
}

async function handleRebuild() {
  await ElMessageBox.confirm('按库存流水重算三口径结存，并返回存在差异的数据。确定继续？', '重建库存', { type: 'warning' })
  const diffs = await rebuildStock({})
  if (!diffs || !diffs.length) {
    ElMessage.success('库存与流水一致，无需修正')
  } else {
    const lines = diffs.map((item) => {
      const parts = []
      if (item.on_hand) parts.push(`在库 ${item.on_hand}`)
      if (item.in_transit) parts.push(`在途 ${item.in_transit}`)
      if (item.pending) parts.push(`待检 ${item.pending}`)
      return `${item.materialName}：${parts.join('，')}`
    })
    ElMessageBox.alert(lines.join('\n'), `已修正 ${diffs.length} 条差异`, { customStyle: { whiteSpace: 'pre-wrap' } })
    load()
  }
}

onMounted(async () => {
  warehouses.value = await listActiveWarehouses()
  load()
})
</script>

<style scoped>
.text-danger {
  color: var(--el-color-danger);
}

.text-success {
  color: var(--el-color-success);
}
</style>
