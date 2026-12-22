<template>
  <div class="public-page">
    <div class="public-card" v-loading="loading">
      <div class="public-header">
        <h1>询价报价</h1>
        <p>链枢 · 制造业供应链智能协同平台</p>
      </div>

      <template v-if="data">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="询价单号">{{ data.inquiryNo }}</el-descriptions-item>
          <el-descriptions-item label="供应商">{{ data.supplierName }}</el-descriptions-item>
          <el-descriptions-item label="报价截止">{{ datetime(data.deadline) }}</el-descriptions-item>
          <el-descriptions-item label="剩余时间">
            <el-tag v-if="data.expired" type="danger" size="small">已截止</el-tag>
            <span v-else>{{ countdown(data.deadline) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="状态" :span="2">
            <el-tag size="small" type="info">{{ dictLabel(INQUIRY_STATUS, data.inquiryStatus) }}</el-tag>
            <span v-if="data.submitCount" class="muted" style="margin-left: 10px">
              已提交 {{ data.submitCount }} 次，仅以最新一版为准
            </span>
          </el-descriptions-item>
        </el-descriptions>

        <div class="section-title">询价明细</div>
        <el-table :data="data.items || []" border size="small">
          <el-table-column prop="materialName" label="物料" min-width="150" />
          <el-table-column prop="spec" label="规格" min-width="120" />
          <el-table-column label="数量" width="100">
            <template #default="{ row }">{{ qty(row.quantity) }}</template>
          </el-table-column>
          <el-table-column prop="unit" label="单位" width="70" />
          <el-table-column label="期望交期" width="110">
            <template #default="{ row }">{{ date(row.expectedDeliveryDate) }}</template>
          </el-table-column>
        </el-table>

        <template v-if="data.canEdit">
          <div class="section-title">填写报价</div>
          <el-table :data="form.items" border size="small">
            <el-table-column prop="materialName" label="物料" min-width="140" />
            <el-table-column prop="spec" label="规格" width="110" />
            <el-table-column label="数量" width="90">
              <template #default="{ row }">{{ qty(row.quantity) }}</template>
            </el-table-column>
            <el-table-column label="税后单价*" width="140">
              <template #default="{ row }"><el-input v-model="row.unitPrice" placeholder="元" /></template>
            </el-table-column>
            <el-table-column label="可供数量" width="130">
              <template #default="{ row }"><el-input v-model="row.availableQty" placeholder="可空" /></template>
            </el-table-column>
            <el-table-column label="现货" width="90">
              <template #default="{ row }"><el-switch v-model="row.inStock" /></template>
            </el-table-column>
            <el-table-column label="交期(天)" width="110">
              <template #default="{ row }"><el-input v-model="row.deliveryDays" /></template>
            </el-table-column>
            <el-table-column label="备注" min-width="140">
              <template #default="{ row }"><el-input v-model="row.remark" /></template>
            </el-table-column>
          </el-table>

          <el-form label-width="110px" style="margin-top: 16px">
            <el-row :gutter="14">
              <el-col :span="8">
                <el-form-item label="报价总额">
                  <span class="amount">{{ money(totalAmount) }} 元</span>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="含税">
                  <el-switch v-model="form.taxIncluded" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="含运费">
                  <el-switch v-model="form.freightIncluded" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="交货周期">
                  <el-input-number v-model="form.deliveryDays" :min="1" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="付款条件">
                  <el-input v-model="form.paymentTerms" placeholder="如 月结 30 天" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="报价有效期">
                  <el-date-picker v-model="form.validUntil" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="运费">
                  <el-input v-model="form.freightAmount" placeholder="可空" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="MOQ">
                  <el-input v-model="form.moq" placeholder="可空" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="可供总量">
                  <el-input v-model="form.supplyQty" placeholder="可空" />
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="备注">
                  <el-input v-model="form.remark" type="textarea" :rows="2" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>

          <div class="step-actions">
            <el-button type="primary" size="large" :loading="submitting" @click="submit">提交报价</el-button>
          </div>
        </template>

        <template v-else>
          <el-alert
            type="info"
            :closable="false"
            style="margin-top: 16px"
            :title="data.expired ? '报价已截止，页面为只读状态' : '当前状态不可修改报价'"
          />
          <div v-if="data.myQuote" class="section-title">我的最新报价</div>
          <el-descriptions v-if="data.myQuote" :column="3" border size="small">
            <el-descriptions-item label="报价总额">{{ money(data.myQuote.totalAmount) }} 元</el-descriptions-item>
            <el-descriptions-item label="含税">{{ data.myQuote.taxIncluded ? '是' : '否' }}</el-descriptions-item>
            <el-descriptions-item label="版本">v{{ data.myQuote.version }}</el-descriptions-item>
            <el-descriptions-item label="交货周期">{{ data.myQuote.deliveryDays }} 天</el-descriptions-item>
            <el-descriptions-item label="付款条件">{{ data.myQuote.paymentTerms || '-' }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ datetime(data.myQuote.createdAt) }}</el-descriptions-item>
          </el-descriptions>
          <el-table v-if="data.myQuoteItems?.length" :data="data.myQuoteItems" border size="small" style="margin-top: 10px">
            <el-table-column prop="materialName" label="物料" min-width="140" />
            <el-table-column prop="spec" label="规格" width="120" />
            <el-table-column label="数量" width="90">
              <template #default="{ row }">{{ qty(row.quantity) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="100">
              <template #default="{ row }">{{ money(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="小计" width="110">
              <template #default="{ row }">{{ money(row.lineTotal) }}</template>
            </el-table-column>
          </el-table>
        </template>
      </template>

      <el-result v-else-if="errorText" icon="warning" title="无法打开报价页" :sub-title="errorText" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { submitPublicQuote, viewPublicQuote } from '@/api/linkshu/public'
import { INQUIRY_STATUS, dictLabel } from '@/utils/dict'
import { countdown, date, datetime, money, qty } from '@/utils/format'

const route = useRoute()
const token = route.params.token

const data = ref(null)
const loading = ref(false)
const submitting = ref(false)
const errorText = ref('')

const form = reactive({
  items: [],
  taxIncluded: true,
  deliveryDays: 30,
  paymentTerms: '月结 30 天',
  validUntil: '',
  freightIncluded: false,
  freightAmount: '',
  moq: '',
  supplyQty: '',
  remark: ''
})

const totalAmount = computed(() =>
  form.items.reduce((sum, item) => {
    const price = Number(item.unitPrice || 0)
    const quantity = Number(item.quantity || 0)
    return sum + price * quantity
  }, 0)
)

async function load() {
  loading.value = true
  try {
    const result = await viewPublicQuote(token)
    data.value = result
    form.taxIncluded = true
    form.deliveryDays = 30
    form.paymentTerms = '月结 30 天'
    form.validUntil = ''
    form.freightIncluded = false
    form.freightAmount = ''
    form.moq = ''
    form.supplyQty = ''
    form.remark = ''

    const myItems = result.myQuoteItems || []
    form.items = (result.items || []).map((item) => {
      const mine = myItems.find((quoteItem) => String(quoteItem.demandItemId) === String(item.id))
      return {
        demandItemId: item.id,
        materialName: item.materialName,
        spec: item.spec,
        quantity: item.quantity,
        unitPrice: mine ? mine.unitPrice : '',
        availableQty: mine ? mine.availableQty : '',
        inStock: mine ? mine.inStock === 1 : true,
        deliveryDays: mine ? mine.deliveryDays : 30,
        remark: mine ? mine.remark : ''
      }
    })

    if (result.myQuote) {
      form.taxIncluded = result.myQuote.taxIncluded === 1
      form.deliveryDays = result.myQuote.deliveryDays || 30
      form.paymentTerms = result.myQuote.paymentTerms || ''
      form.validUntil = result.myQuote.validUntil || ''
      form.freightIncluded = result.myQuote.freightIncluded === 1
      form.freightAmount = result.myQuote.freightAmount || ''
      form.moq = result.myQuote.moq || ''
      form.supplyQty = result.myQuote.supplyQty || ''
      form.remark = result.myQuote.remark || ''
    }
  } catch (e) {
    errorText.value = e.message || '链接无效或已过期'
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (form.items.some((item) => !item.unitPrice)) {
    ElMessage.warning('请为每行填写税后单价')
    return
  }
  submitting.value = true
  try {
    await submitPublicQuote(token, {
      items: form.items.map((item) => ({
        demandItemId: item.demandItemId,
        materialName: item.materialName,
        spec: item.spec,
        unitPrice: item.unitPrice,
        quantity: item.quantity,
        availableQty: item.availableQty || null,
        inStock: item.inStock,
        deliveryDays: item.deliveryDays,
        remark: item.remark
      })),
      taxIncluded: form.taxIncluded,
      deliveryDays: form.deliveryDays,
      paymentTerms: form.paymentTerms,
      validUntil: form.validUntil || null,
      freightIncluded: form.freightIncluded,
      freightAmount: form.freightAmount || null,
      moq: form.moq || null,
      supplyQty: form.supplyQty || null,
      remark: form.remark
    })
    ElMessage.success('报价已提交')
    await load()
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.step-actions {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}
</style>
