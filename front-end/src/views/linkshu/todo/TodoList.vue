<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <span class="page-title" style="margin: 0">我的待办</span>
        <el-button @click="load">刷新</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="typeOf(row.type).type">{{ typeOf(row.type).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="待办" min-width="200" />
        <el-table-column prop="poNo" label="订单号" width="190" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column prop="detail" label="说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="确认截止" width="160">
          <template #default="{ row }">{{ datetime(row.confirmDeadline) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/orders/${row.poId}`)">查看订单</el-button>
            <el-button
              v-if="row.type === 'PO_FALLBACK' && auth.hasPerm('po:send')"
              link
              type="warning"
              @click="handleFallback(row)"
            >发送替补</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!rows.length && !loading" description="暂无待办" :image-size="70" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listOrderTodos, sendFallbackOrder } from '@/api/linkshu/order'
import { useAuthStore } from '@/stores/auth'
import { datetime, money } from '@/utils/format'

const router = useRouter()
const auth = useAuthStore()

const rows = ref([])
const loading = ref(false)

const TYPES = {
  PO_SECOND_CONFIRM: { text: '订单二次确认', type: 'warning' },
  PO_PHONE_TODO: { text: '电话催办', type: 'danger' },
  PO_FALLBACK: { text: '待发替补', type: 'warning' }
}

function typeOf(type) {
  return TYPES[type] || { text: type, type: 'info' }
}

async function load() {
  loading.value = true
  try {
    rows.value = await listOrderTodos()
  } finally {
    loading.value = false
  }
}

async function handleFallback(row) {
  await ElMessageBox.confirm(`向 ${row.suggestion?.supplierName || '下一家供应商'} 发送替补订单？`, '发送替补', {
    type: 'warning'
  })
  const newId = await sendFallbackOrder(row.poId)
  ElMessage.success('替补订单已生成')
  router.push(`/app/orders/${newId}`)
}

onMounted(load)
</script>
