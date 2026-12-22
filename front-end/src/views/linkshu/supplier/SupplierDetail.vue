<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="supplier">
      <div class="detail-head">
        <div>
          <span class="page-title">{{ supplier.name }}</span>
          <el-tag :type="dictType(SUPPLIER_STATUS, supplier.status)">{{ dictLabel(SUPPLIER_STATUS, supplier.status) }}</el-tag>
          <el-tag v-if="supplier.ratingTag" :type="dictType(RATING_TAG, supplier.ratingTag)" style="margin-left: 6px">
            {{ dictLabel(RATING_TAG, supplier.ratingTag) }}
          </el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button v-if="auth.hasPerm('supplier:update')" @click="handleRecalculate">重算评级</el-button>
          <el-button v-if="auth.hasPerm('supplier:update')" @click="handleVectorSync">重建知识库</el-button>
        </div>
      </div>

      <el-descriptions :column="3" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="编码">{{ supplier.code }}</el-descriptions-item>
        <el-descriptions-item label="统一社会信用代码">{{ supplier.unifiedCreditCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="法人">{{ supplier.legalRep || '-' }}</el-descriptions-item>
        <el-descriptions-item label="规模">{{ SCALE[supplier.scale] || supplier.scale || '-' }}</el-descriptions-item>
        <el-descriptions-item label="综合分">{{ supplier.ratingTotal == null ? '-' : money(supplier.ratingTotal, 1) }}</el-descriptions-item>
        <el-descriptions-item label="来源">{{ supplier.source || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系人">{{ supplier.contactName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="电话">{{ supplier.contactPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ supplier.contactEmail || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地址" :span="3">
          {{ [supplier.province, supplier.city, supplier.address].filter(Boolean).join(' ') || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="审核时间">{{ datetime(supplier.approvedAt) }}</el-descriptions-item>
        <el-descriptions-item label="创建时间" :span="2">{{ datetime(supplier.createdAt) }}</el-descriptions-item>
      </el-descriptions>

      <div class="section-title">可供品类</div>
      <el-table :data="products" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" min-width="120" />
        <el-table-column prop="craft" label="工艺" min-width="110" />
        <el-table-column prop="capacity" label="产能" width="130" />
        <el-table-column label="MOQ" width="90">
          <template #default="{ row }">{{ qty(row.moq) }}</template>
        </el-table-column>
        <el-table-column label="参考价" width="100">
          <template #default="{ row }">{{ row.refPrice ? money(row.refPrice) : '-' }}</template>
        </el-table-column>
        <el-table-column label="交期(天)" width="90">
          <template #default="{ row }">{{ row.leadTimeDays ?? '-' }}</template>
        </el-table-column>
      </el-table>

      <div class="section-title">资质</div>
      <el-table :data="qualifications" border size="small">
        <el-table-column label="类型" width="150">
          <template #default="{ row }">{{ QUAL_TYPE[row.qualType] || row.qualType }}</template>
        </el-table-column>
        <el-table-column prop="certNo" label="证书编号" min-width="150" />
        <el-table-column prop="issuer" label="发证机构" min-width="140" />
        <el-table-column label="有效期" min-width="200">
          <template #default="{ row }">{{ date(row.validFrom) }} ~ {{ date(row.validUntil) }}</template>
        </el-table-column>
      </el-table>

      <div class="section-title">资质文件</div>
      <div v-if="documents.length" class="doc-list">
        <a v-for="doc in documents" :key="doc.id" :href="doc.url" target="_blank" class="doc-item">
          {{ doc.originalFilename }}
          <span class="muted">（{{ Math.ceil((doc.fileSize || 0) / 1024) }} KB）</span>
        </a>
      </div>
      <div v-else class="muted">暂无文件</div>

      <div class="section-title">评级历史</div>
      <el-table :data="ratings" border size="small">
        <el-table-column label="资质分" width="100">
          <template #default="{ row }">{{ row.qualificationScore ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="履约分" width="100">
          <template #default="{ row }">{{ row.performanceScore ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="综合分" width="100">
          <template #default="{ row }">{{ row.totalScore ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="标签" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(RATING_TAG, row.tag)">{{ dictLabel(RATING_TAG, row.tag) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="detail" label="评分依据" min-width="240" show-overflow-tooltip />
        <el-table-column label="计算时间" width="160">
          <template #default="{ row }">{{ datetime(row.calculatedAt || row.createdAt) }}</template>
        </el-table-column>
      </el-table>

      <div class="section-title">申请记录</div>
      <el-descriptions v-if="application" :column="3" border size="small">
        <el-descriptions-item label="申请人">{{ application.applicantName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核状态">{{ dictLabel(APPLICATION_STATUS, application.status) }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ datetime(application.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="审核意见" :span="3">{{ application.reviewComment || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div v-else class="muted">暂无申请记录</div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getSupplier,
  listSupplierRatings,
  recalculateRating,
  syncSupplierVector
} from '@/api/linkshu/supplier'
import { useAuthStore } from '@/stores/auth'
import {
  APPLICATION_STATUS,
  QUAL_TYPE,
  RATING_TAG,
  SCALE,
  SUPPLIER_STATUS,
  dictLabel,
  dictType
} from '@/utils/dict'
import { date, datetime, money, qty } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const supplier = ref(null)
const application = ref(null)
const products = ref([])
const qualifications = ref([])
const documents = ref([])
const ratings = ref([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await getSupplier(route.params.id)
    supplier.value = data.supplier
    application.value = data.application
    products.value = data.products || []
    qualifications.value = data.qualifications || []
    documents.value = data.documents || []
    ratings.value = await listSupplierRatings(route.params.id)
  } finally {
    loading.value = false
  }
}

async function handleRecalculate() {
  const rating = await recalculateRating(route.params.id)
  ElMessage.success(`评级已重算：${rating.totalScore ?? '-'}`)
  load()
}

async function handleVectorSync() {
  const count = await syncSupplierVector(route.params.id)
  ElMessage.success(`知识库已重建，共写入 ${count} 个片段`)
}

onMounted(load)
</script>

<style scoped>
.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.detail-head .page-title {
  margin-right: 10px;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.doc-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.doc-item {
  color: var(--el-color-primary);
  text-decoration: none;
}

.doc-item:hover {
  text-decoration: underline;
}
</style>
