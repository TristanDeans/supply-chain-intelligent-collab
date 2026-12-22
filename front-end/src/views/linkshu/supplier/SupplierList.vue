<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="供应商名称/编码/信用代码" clearable style="width: 240px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.ratingTag" placeholder="全部标签" clearable style="width: 130px">
          <el-option v-for="item in tagOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="code" label="编码" width="110" />
        <el-table-column prop="name" label="供应商名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="联系人" width="140">
          <template #default="{ row }">{{ row.contactName || '-' }} {{ row.contactPhone || '' }}</template>
        </el-table-column>
        <el-table-column prop="contactEmail" label="邮箱" min-width="170" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(SUPPLIER_STATUS, row.status)">
              {{ dictLabel(SUPPLIER_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="综合分" width="90">
          <template #default="{ row }">{{ row.ratingTotal == null ? '-' : money(row.ratingTotal, 1) }}</template>
        </el-table-column>
        <el-table-column label="标签" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.ratingTag" size="small" :type="dictType(RATING_TAG, row.ratingTag)">
              {{ dictLabel(RATING_TAG, row.ratingTag) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/suppliers/${row.id}`)">详情</el-button>
            <el-button v-if="auth.hasPerm('supplier:update')" link type="primary" @click="handleRecalculate(row)">
              重算评级
            </el-button>
            <el-dropdown v-if="auth.hasPerm('supplier:update')" trigger="click" @command="(status) => handleStatus(row, status)">
              <el-button link type="warning">状态</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="ACTIVE">启用</el-dropdown-item>
                  <el-dropdown-item command="INACTIVE">停用</el-dropdown-item>
                  <el-dropdown-item command="BLACKLIST">拉黑</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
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
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changeSupplierStatus, pageSuppliers, recalculateRating } from '@/api/linkshu/supplier'
import { useAuthStore } from '@/stores/auth'
import { RATING_TAG, SUPPLIER_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { money } from '@/utils/format'

const auth = useAuthStore()
const router = useRouter()

const query = reactive({ keyword: '', status: '', ratingTag: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusOptions = dictOptions(SUPPLIER_STATUS)
const tagOptions = dictOptions(RATING_TAG)

async function load() {
  loading.value = true
  try {
    const data = await pageSuppliers(query)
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
  query.ratingTag = ''
  query.currentPage = 1
  load()
}

async function handleRecalculate(row) {
  const rating = await recalculateRating(row.id)
  ElMessage.success(`评级已重算：${rating.totalScore ?? '-'}`)
  load()
}

async function handleStatus(row, status) {
  if (status === row.status) return
  await ElMessageBox.confirm(`确定将「${row.name}」状态改为 ${dictLabel(SUPPLIER_STATUS, status)} 吗？`, '提示', {
    type: 'warning'
  })
  await changeSupplierStatus(row.id, status)
  ElMessage.success('状态已更新')
  load()
}

onMounted(load)
</script>
