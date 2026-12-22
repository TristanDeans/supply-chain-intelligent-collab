<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="资源 ID / 详情关键字" clearable style="width: 200px" @keyup.enter="search" />
        <el-input v-model="query.username" placeholder="操作人" clearable style="width: 140px" @keyup.enter="search" />
        <el-input v-model="query.action" placeholder="动作，如 LOGIN" clearable style="width: 160px" @keyup.enter="search" />
        <el-input v-model="query.resourceType" placeholder="资源类型，如 supplier" clearable style="width: 180px" @keyup.enter="search" />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column label="时间" width="165">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column prop="username" label="操作人" width="120" />
        <el-table-column prop="action" label="动作" width="160" />
        <el-table-column prop="resourceType" label="资源类型" width="130" />
        <el-table-column prop="resourceId" label="资源 ID" width="170" show-overflow-tooltip />
        <el-table-column prop="ip" label="IP" width="130" />
        <el-table-column prop="detail" label="详情" min-width="240" show-overflow-tooltip />
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.currentPage"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="detailVisible" title="审计详情" width="620px">
      <div class="pre-wrap detail-box">{{ detailText }}</div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { pageAuditLogs } from '@/api/linkshu/auth'
import { datetime, parseJson } from '@/utils/format'

const query = reactive({
  keyword: '',
  username: '',
  action: '',
  resourceType: '',
  currentPage: 1,
  pageSize: 20
})
const rows = ref([])
const total = ref(0)
const loading = ref(false)

const detailVisible = ref(false)
const detailText = ref('')

async function load() {
  loading.value = true
  try {
    const data = await pageAuditLogs(query)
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
  query.username = ''
  query.action = ''
  query.resourceType = ''
  query.currentPage = 1
  load()
}

function showDetail(row) {
  const parsed = parseJson(row.detail, null)
  detailText.value = parsed ? JSON.stringify(parsed, null, 2) : row.detail || '无详情'
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.detail-box {
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  border-radius: 4px;
  padding: 12px;
  max-height: 480px;
  overflow-y: auto;
  font-family: Consolas, monospace;
  font-size: 12px;
}
</style>
