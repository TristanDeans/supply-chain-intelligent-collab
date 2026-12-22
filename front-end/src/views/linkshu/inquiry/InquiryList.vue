<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="询价单号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="inquiryNo" label="询价单号" width="200" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(INQUIRY_STATUS, row.status)">
              {{ dictLabel(INQUIRY_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报价截止" width="180">
          <template #default="{ row }">{{ datetime(row.deadline) }}</template>
        </el-table-column>
        <el-table-column label="剩余时间" width="150">
          <template #default="{ row }">
            <span :class="{ 'text-danger': countdown(row.deadline) === '已超时' }">
              {{ row.status === 'CREATED' || row.status === 'SENT' || row.status === 'PARTIAL' ? countdown(row.deadline) : '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="发送时间" width="170">
          <template #default="{ row }">{{ datetime(row.sentAt) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/inquiries/${row.id}`)">详情</el-button>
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
import { pageInquiries } from '@/api/linkshu/inquiry'
import { INQUIRY_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { countdown, datetime } from '@/utils/format'

const router = useRouter()
const query = reactive({ keyword: '', status: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusOptions = dictOptions(INQUIRY_STATUS)

async function load() {
  loading.value = true
  try {
    const data = await pageInquiries(query)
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

onMounted(load)
</script>

<style scoped>
.text-danger {
  color: var(--el-color-danger);
}
</style>
