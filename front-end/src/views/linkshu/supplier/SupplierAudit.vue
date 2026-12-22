<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="申请人/企业名称" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="待审核" value="PENDING" />
          <el-option label="已通过" value="APPROVED" />
          <el-option label="已驳回" value="REJECTED" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="applicantName" label="申请人" width="140" />
        <el-table-column label="申请企业" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ payloadOf(row).name || '-' }}</template>
        </el-table-column>
        <el-table-column label="统一社会信用代码" width="200">
          <template #default="{ row }">{{ payloadOf(row).unifiedCreditCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(APPLICATION_STATUS, row.status)">
              {{ dictLabel(APPLICATION_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="160">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="success" @click="approve(row)">通过</el-button>
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="reject(row)">驳回</el-button>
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

    <el-drawer v-model="drawerVisible" title="供应商申请详情" size="720px">
      <div v-loading="detailLoading" v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="企业名称">{{ applyPayload.name }}</el-descriptions-item>
          <el-descriptions-item label="信用代码">{{ applyPayload.unifiedCreditCode }}</el-descriptions-item>
          <el-descriptions-item label="法人">{{ applyPayload.legalRep || '-' }}</el-descriptions-item>
          <el-descriptions-item label="规模">{{ SCALE[applyPayload.scale] || applyPayload.scale || '-' }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ applyPayload.contactName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ applyPayload.contactPhone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ applyPayload.contactEmail || '-' }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ applyPayload.applicantName || detail.application?.applicantName }}</el-descriptions-item>
          <el-descriptions-item label="地址" :span="2">
            {{ [applyPayload.province, applyPayload.city, applyPayload.address].filter(Boolean).join(' ') || '-' }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="section-title">可供品类</div>
        <el-table :data="detail.products || []" border size="small">
          <el-table-column prop="materialName" label="物料" min-width="120" />
          <el-table-column prop="spec" label="规格" min-width="110" />
          <el-table-column prop="capacity" label="产能" width="120" />
          <el-table-column label="MOQ" width="80">
            <template #default="{ row }">{{ qty(row.moq) }}</template>
          </el-table-column>
          <el-table-column label="参考价" width="90">
            <template #default="{ row }">{{ row.refPrice ? money(row.refPrice) : '-' }}</template>
          </el-table-column>
          <el-table-column label="交期(天)" width="90">
            <template #default="{ row }">{{ row.leadTimeDays ?? '-' }}</template>
          </el-table-column>
        </el-table>

        <div class="section-title">资质</div>
        <el-table :data="detail.qualifications || []" border size="small">
          <el-table-column label="类型" width="160">
            <template #default="{ row }">{{ QUAL_TYPE[row.qualType] || row.qualType }}</template>
          </el-table-column>
          <el-table-column prop="certNo" label="证书编号" min-width="140" />
          <el-table-column label="有效期" min-width="190">
            <template #default="{ row }">{{ date(row.validFrom) }} ~ {{ date(row.validUntil) }}</template>
          </el-table-column>
        </el-table>

        <div class="section-title">资质文件</div>
        <div v-if="(detail.documents || []).length" class="doc-list">
          <a v-for="doc in detail.documents" :key="doc.id" :href="doc.url" target="_blank" class="doc-item">
            {{ doc.originalFilename }}
          </a>
        </div>
        <div v-else class="muted">无文件</div>

        <div style="margin-top: 20px" v-if="detail.application?.status === 'PENDING'">
          <el-input v-model="reviewComment" type="textarea" :rows="2" placeholder="审核意见（通过可空，驳回必填）" />
          <div style="margin-top: 10px">
            <el-button type="success" :loading="acting" @click="approve(detail.application)">审核通过</el-button>
            <el-button type="danger" :loading="acting" @click="reject(detail.application)">驳回</el-button>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  approveSupplierApplication,
  getSupplierApplication,
  pageSupplierApplications,
  rejectSupplierApplication
} from '@/api/linkshu/supplier'
import { APPLICATION_STATUS, QUAL_TYPE, SCALE, dictLabel, dictType } from '@/utils/dict'
import { date, datetime, money, parseJson, qty } from '@/utils/format'

const query = reactive({ keyword: '', status: 'PENDING', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const reviewComment = ref('')
const acting = ref(false)

const applyPayload = computed(() => parseJson(detail.value?.application?.payload, {}))

function payloadOf(row) {
  return parseJson(row.payload, {})
}

async function load() {
  loading.value = true
  try {
    const data = await pageSupplierApplications(query)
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

async function openDetail(row) {
  drawerVisible.value = true
  detailLoading.value = true
  reviewComment.value = ''
  try {
    detail.value = await getSupplierApplication(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function approve(row) {
  await ElMessageBox.confirm('确认通过该供应商申请？通过后将自动评级并写入知识库。', '审核通过', { type: 'warning' })
  acting.value = true
  try {
    await approveSupplierApplication(row.id, reviewComment.value || undefined)
    ElMessage.success('已通过')
    drawerVisible.value = false
    load()
  } finally {
    acting.value = false
  }
}

async function reject(row) {
  const input = reviewComment.value
    ? { value: reviewComment.value }
    : await ElMessageBox.prompt('请填写驳回原因：', '审核驳回', {
        inputValidator: (value) => (value ? true : '必须填写驳回原因')
      })
  acting.value = true
  try {
    await rejectSupplierApplication(row.id, input.value)
    ElMessage.success('已驳回')
    drawerVisible.value = false
    load()
  } finally {
    acting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.doc-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.doc-item {
  color: var(--el-color-primary);
  text-decoration: none;
}
</style>
