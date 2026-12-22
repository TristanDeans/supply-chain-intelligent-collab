<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-select v-model="query.bizType" placeholder="全部业务类型" clearable style="width: 170px">
          <el-option label="询价发送" value="INQUIRY_SEND" />
          <el-option label="订单发送" value="PO_SEND" />
          <el-option label="订单提醒" value="PO_REMIND" />
          <el-option label="订单关闭" value="PO_CLOSE" />
          <el-option label="入驻申请受理" value="SUPPLIER_APPLY_RECEIVED" />
          <el-option label="入驻审核通过" value="SUPPLIER_APPLY_APPROVED" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
          <el-option label="成功" value="SENT" />
          <el-option label="失败" value="FAILED" />
          <el-option label="待发送" value="PENDING" />
          <el-option label="未启用SMTP" value="SKIPPED" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column label="时间" width="165">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="业务类型" width="140">
          <template #default="{ row }">{{ dictLabel(NOTIFY_BIZ_TYPE, row.bizType) }}</template>
        </el-table-column>
        <el-table-column prop="recipient" label="收件人" min-width="180" show-overflow-tooltip />
        <el-table-column prop="subject" label="主题" min-width="240" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(NOTIFY_STATUS, row.status)">{{ dictLabel(NOTIFY_STATUS, row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="retryCount" label="重试" width="70" />
        <el-table-column prop="errorMsg" label="错误" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="preview(row)">预览</el-button>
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

    <el-dialog v-model="previewVisible" title="邮件正文预览" width="680px">
      <div class="pre-wrap preview-box" v-html="previewBody"></div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { pageNotifications, previewNotification } from '@/api/linkshu/inquiry'
import { NOTIFY_BIZ_TYPE, NOTIFY_STATUS, dictLabel, dictType } from '@/utils/dict'
import { datetime } from '@/utils/format'

const query = reactive({ bizType: '', status: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)

const previewVisible = ref(false)
const previewBody = ref('')

async function load() {
  loading.value = true
  try {
    const data = await pageNotifications(query)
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
  query.bizType = ''
  query.status = ''
  query.currentPage = 1
  load()
}

async function preview(row) {
  try {
    previewBody.value = await previewNotification(row.id)
    previewVisible.value = true
  } catch (e) {
    ElMessage.warning('正文已过期或不存在')
  }
}

onMounted(load)
</script>

<style scoped>
.preview-box {
  max-height: 480px;
  overflow-y: auto;
  border: 1px solid var(--art-card-border);
  padding: 14px;
  border-radius: 4px;
}
</style>
