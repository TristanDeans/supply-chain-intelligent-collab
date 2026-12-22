<template>
  <div class="page" v-loading="loading">
    <div class="page-card" v-if="detail">
      <div class="detail-head">
        <div>
          <span class="page-title">{{ detail.inquiry.inquiryNo }}</span>
          <el-tag :type="dictType(INQUIRY_STATUS, detail.inquiry.status)">
            {{ dictLabel(INQUIRY_STATUS, detail.inquiry.status) }}
          </el-tag>
        </div>
        <div class="head-actions">
          <el-button @click="router.back()">返回</el-button>
          <el-button
            v-if="auth.hasPerm('inquiry:create') && !['CANCELLED', 'TIMEOUT', 'APPROVED', 'EVALUATED'].includes(detail.inquiry.status)"
            type="warning"
            plain
            @click="handleClose"
          >关闭询价</el-button>
          <el-button v-if="auth.hasPerm('inquiry:create')" type="primary" @click="openManual">代录报价</el-button>
        </div>
      </div>

      <el-descriptions :column="4" border size="small" style="margin-top: 14px">
        <el-descriptions-item label="关联需求">
          <el-button link type="primary" @click="router.push(`/app/demands/${detail.inquiry.demandId}`)">
            {{ detail.demandNo || detail.inquiry.demandId }}
          </el-button>
        </el-descriptions-item>
        <el-descriptions-item label="需求标题">{{ detail.demandTitle || '-' }}</el-descriptions-item>
        <el-descriptions-item label="报价截止">{{ datetime(detail.inquiry.deadline) }}</el-descriptions-item>
        <el-descriptions-item label="回价进度">
          <el-tag size="small" :type="detail.respondedCount === detail.totalCount ? 'success' : 'warning'">
            {{ detail.respondedCount }} / {{ detail.totalCount }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <div class="section-title">询价明细</div>
      <el-table :data="detail.items || []" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="140" />
        <el-table-column prop="spec" label="规格" min-width="120" />
        <el-table-column label="数量" width="100">
          <template #default="{ row }">{{ qty(row.quantity) }}</template>
        </el-table-column>
        <el-table-column prop="unit" label="单位" width="70" />
        <el-table-column label="期望交期" width="110">
          <template #default="{ row }">{{ date(row.expectedDeliveryDate) }}</template>
        </el-table-column>
      </el-table>

      <div class="section-title">邀请供应商</div>
      <el-table :data="detail.suppliers || []" border size="small">
        <el-table-column prop="supplierName" label="供应商" min-width="170" />
        <el-table-column label="发送状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(SEND_STATUS, row.sendStatus)">
              {{ dictLabel(SEND_STATUS, row.sendStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发送时间" width="170">
          <template #default="{ row }">{{ datetime(row.sentAt) }}</template>
        </el-table-column>
        <el-table-column label="回价" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.respondedAt" size="small" type="success">已报价</el-tag>
            <el-tag v-else size="small" type="info">未报价</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报价总额" width="120">
          <template #default="{ row }">{{ row.quoteTotal == null ? '-' : money(row.quoteTotal) }}</template>
        </el-table-column>
        <el-table-column label="报价链接" min-width="220">
          <template #default="{ row }">
            <a v-if="row.quoteUrl" :href="row.quoteUrl" target="_blank" class="link">{{ row.quoteUrl }}</a>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="auth.hasPerm('inquiry:create')" link type="primary" @click="handleResend(row)">重发邮件</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="section-title">报价对比</div>
      <el-table :data="quotedSuppliers" border size="small">
        <el-table-column prop="supplierName" label="供应商" min-width="170" />
        <el-table-column label="报价总额" width="120">
          <template #default="{ row }">{{ money(row.quoteTotal) }}</template>
        </el-table-column>
        <el-table-column label="版本" width="80">
          <template #default="{ row }">v{{ row.quoteVersion }}</template>
        </el-table-column>
        <el-table-column label="报价时间" width="170">
          <template #default="{ row }">{{ datetime(row.respondedAt) }}</template>
        </el-table-column>
        <el-table-column label="行明细" min-width="300">
          <template #default="{ row }">
            <div v-if="row.quoteItems && row.quoteItems.length" class="quote-items">
              <span v-for="item in row.quoteItems" :key="item.id" class="quote-item">
                {{ item.materialName }} {{ qty(item.quantity) }}{{ item.unit || '' }} × {{ money(item.unitPrice) }} 元
              </span>
            </div>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!quotedSuppliers.length" description="暂无报价" :image-size="70" />
    </div>

    <el-dialog v-model="manualVisible" title="代录电话报价" width="820px">
      <el-form label-width="100px">
        <el-form-item label="供应商">
          <el-select v-model="manual.supplierId" placeholder="选择被邀供应商" style="width: 260px">
            <el-option v-for="s in detail?.suppliers || []" :key="s.supplierId" :label="s.supplierName" :value="s.supplierId" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-table :data="manual.items" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="130" />
        <el-table-column prop="spec" label="规格" width="110" />
        <el-table-column label="数量" width="90">
          <template #default="{ row }">{{ qty(row.quantity) }}</template>
        </el-table-column>
        <el-table-column label="税后单价" width="130">
          <template #default="{ row }"><el-input v-model="row.unitPrice" placeholder="单价" /></template>
        </el-table-column>
        <el-table-column label="可供数量" width="130">
          <template #default="{ row }"><el-input v-model="row.availableQty" placeholder="可空" /></template>
        </el-table-column>
        <el-table-column label="交期(天)" width="110">
          <template #default="{ row }"><el-input v-model="row.deliveryDays" /></template>
        </el-table-column>
      </el-table>
      <el-form label-width="100px" style="margin-top: 12px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="交货周期">
              <el-input-number v-model="manual.deliveryDays" :min="1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="付款条件">
              <el-input v-model="manual.paymentTerms" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="含税">
              <el-switch v-model="manual.taxIncluded" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="含运费">
              <el-switch v-model="manual.freightIncluded" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="运费">
              <el-input v-model="manual.freightAmount" placeholder="可空" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="MOQ">
              <el-input v-model="manual.moq" placeholder="可空" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="manual.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="manualVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitManual">提交报价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { closeInquiry, getInquiry, manualQuote, resendInquiry } from '@/api/linkshu/inquiry'
import { useAuthStore } from '@/stores/auth'
import { INQUIRY_STATUS, SEND_STATUS, dictLabel, dictType } from '@/utils/dict'
import { date, datetime, money, qty } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const inquiryId = route.params.id

const detail = ref(null)
const loading = ref(false)

const manualVisible = ref(false)
const saving = ref(false)
const manual = reactive({
  supplierId: '',
  items: [],
  taxIncluded: true,
  deliveryDays: 30,
  paymentTerms: '月结 30 天',
  freightIncluded: false,
  freightAmount: '',
  moq: '',
  remark: ''
})

const quotedSuppliers = computed(() =>
  (detail.value?.suppliers || []).filter((item) => item.quoteTotal != null)
)

async function load() {
  loading.value = true
  try {
    detail.value = await getInquiry(inquiryId)
  } finally {
    loading.value = false
  }
}

async function handleResend(row) {
  await resendInquiry(inquiryId, row.supplierId)
  ElMessage.success('已重新发送询价邮件')
  load()
}

async function handleClose() {
  await ElMessageBox.confirm('关闭后供应商不能再提交报价，确定关闭？', '提示', { type: 'warning' })
  await closeInquiry(inquiryId)
  ElMessage.success('询价已关闭')
  load()
}

function openManual() {
  manual.supplierId = ''
  manual.deliveryDays = 30
  manual.paymentTerms = '月结 30 天'
  manual.taxIncluded = true
  manual.freightIncluded = false
  manual.freightAmount = ''
  manual.moq = ''
  manual.remark = ''
  manual.items = (detail.value?.items || []).map((item) => ({
    demandItemId: item.id,
    materialName: item.materialName,
    spec: item.spec,
    quantity: item.quantity,
    unitPrice: '',
    availableQty: '',
    deliveryDays: 30,
    inStock: true
  }))
  manualVisible.value = true
}

async function submitManual() {
  if (!manual.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  if (manual.items.some((item) => !item.unitPrice)) {
    ElMessage.warning('请为每行填写税后单价')
    return
  }
  saving.value = true
  try {
    await manualQuote(inquiryId, {
      supplierId: manual.supplierId,
      quote: {
        items: manual.items.map((item) => ({
          demandItemId: item.demandItemId,
          materialName: item.materialName,
          spec: item.spec,
          unitPrice: item.unitPrice,
          quantity: item.quantity,
          availableQty: item.availableQty || null,
          inStock: item.inStock,
          deliveryDays: item.deliveryDays
        })),
        taxIncluded: manual.taxIncluded,
        deliveryDays: manual.deliveryDays,
        paymentTerms: manual.paymentTerms,
        freightIncluded: manual.freightIncluded,
        freightAmount: manual.freightAmount || null,
        moq: manual.moq || null,
        remark: manual.remark
      }
    })
    ElMessage.success('报价已代录')
    manualVisible.value = false
    load()
  } finally {
    saving.value = false
  }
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

.link {
  color: var(--el-color-primary);
  text-decoration: none;
  word-break: break-all;
}

.quote-items {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.quote-item {
  font-size: 12px;
  color: var(--art-gray-700);
}
</style>
