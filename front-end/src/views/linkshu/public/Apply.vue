<template>
  <div class="public-page">
    <div class="public-card">
      <div class="public-header">
        <h1>链枢 · 供应商注册</h1>
        <p>提交企业资料与可供品类，审核通过后即可接收询价与采购订单</p>
      </div>

      <el-steps :active="step" align-center finish-status="success" style="margin-bottom: 26px">
        <el-step title="企业信息" />
        <el-step title="品类与资质" />
        <el-step title="提交完成" />
      </el-steps>

      <template v-if="step === 0">
        <el-form :model="form" label-width="120px" label-position="right">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="企业名称" required>
                <el-input v-model="form.name" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="信用代码" required>
                <el-input v-model="form.unifiedCreditCode" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="法定代表人">
                <el-input v-model="form.legalRep" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="企业规模">
                <el-select v-model="form.scale" placeholder="选择规模" style="width: 100%">
                  <el-option label="小型" value="SMALL" />
                  <el-option label="中型" value="MEDIUM" />
                  <el-option label="大型" value="LARGE" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="省份">
                <el-input v-model="form.province" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="城市">
                <el-input v-model="form.city" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="详细地址">
                <el-input v-model="form.address" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="联系人" required>
                <el-input v-model="form.contactName" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="联系电话" required>
                <el-input v-model="form.contactPhone" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="联系邮箱" required>
                <el-input v-model="form.contactEmail" placeholder="用于接收询价和订单邮件" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="申请人">
                <el-input v-model="form.applicantName" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
        <div class="step-actions">
          <el-button type="primary" @click="nextFromBase">下一步</el-button>
        </div>
      </template>

      <template v-if="step === 1">
        <div class="section-title">可供品类</div>
        <el-table :data="form.products" border size="small">
          <el-table-column label="品类" width="170">
            <template #default="{ row }">
              <el-select v-model="row.categoryId" filterable placeholder="选择品类" style="width: 100%">
                <el-option
                  v-for="c in categories"
                  :key="c.id"
                  :label="c.level === 1 ? `【大类】${c.name}` : c.name"
                  :value="c.id"
                />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="物料名称" width="150">
            <template #default="{ row }"><el-input v-model="row.materialName" /></template>
          </el-table-column>
          <el-table-column label="规格" width="120">
            <template #default="{ row }"><el-input v-model="row.spec" /></template>
          </el-table-column>
          <el-table-column label="产能" width="120">
            <template #default="{ row }"><el-input v-model="row.capacity" placeholder="如 50万件/月" /></template>
          </el-table-column>
          <el-table-column label="MOQ" width="110">
            <template #default="{ row }"><el-input v-model="row.moq" placeholder="如 100" /></template>
          </el-table-column>
          <el-table-column label="单位" width="88">
            <template #default="{ row }"><el-input v-model="row.unit" placeholder="个/件/套" /></template>
          </el-table-column>
          <el-table-column label="参考价(元)" width="125">
            <template #default="{ row }"><el-input v-model="row.refPrice" placeholder="如 20000 或 2万" /></template>
          </el-table-column>
          <el-table-column label="交期(天)" width="95">
            <template #default="{ row }"><el-input v-model="row.leadTimeDays" placeholder="如 7" /></template>
          </el-table-column>
          <el-table-column label="操作" width="60">
            <template #default="{ $index }">
              <el-button link type="danger" @click="form.products.splice($index, 1)">删</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top: 6px; font-size: 12px; color: #909399">
          MOQ 填最小起订数量，数字可直接填 100，也可填 100万（自动换算为 1000000）；单位填个 / 件 / 套 / 台等计量单位；参考价填数字，可填 20000 或 2万（自动换算为 20000 元）；交期填整数天数。
        </div>
        <el-button size="small" plain style="margin-top: 8px" @click="addProduct">新增品类行</el-button>

        <div class="section-title">资质信息</div>
        <el-table :data="form.qualifications" border size="small">
          <el-table-column label="资质类型" width="180">
            <template #default="{ row }">
              <el-select v-model="row.qualType" placeholder="选择类型" style="width: 100%">
                <el-option label="营业执照" value="BUSINESS_LICENSE" />
                <el-option label="ISO9001 质量体系" value="ISO9001" />
                <el-option label="ISO14001 环境体系" value="ISO14001" />
                <el-option label="税务登记" value="TAX_REGISTRATION" />
                <el-option label="其他" value="OTHER" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="证书编号" width="160">
            <template #default="{ row }"><el-input v-model="row.certNo" /></template>
          </el-table-column>
          <el-table-column label="发证机构" width="160">
            <template #default="{ row }"><el-input v-model="row.issuer" /></template>
          </el-table-column>
          <el-table-column label="有效期起" width="150">
            <template #default="{ row }">
              <el-date-picker v-model="row.validFrom" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="有效期止" width="150">
            <template #default="{ row }">
              <el-date-picker v-model="row.validUntil" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="附件" width="140">
            <template #default="{ row }">
              <el-upload :auto-upload="false" :show-file-list="false" accept=".jpg,.jpeg,.png,.pdf,.docx,.xlsx" :on-change="(file) => pickQualFile(row, file)">
                <el-button size="small">{{ row.fileName || '选择文件' }}</el-button>
              </el-upload>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="60">
            <template #default="{ $index }">
              <el-button link type="danger" @click="form.qualifications.splice($index, 1)">删</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-button size="small" plain style="margin-top: 8px" @click="addQualification">新增资质行</el-button>

        <div class="section-title">其他资质文件</div>
        <el-upload
          :auto-upload="false"
          multiple
          accept=".jpg,.jpeg,.png,.pdf,.docx,.xlsx"
          v-model:file-list="extraFileList"
          :show-file-list="true"
          :on-change="onExtraFileChange"
          :on-remove="onExtraFileRemove"
        >
          <el-button size="small">选择文件（图片/PDF/Office）</el-button>
        </el-upload>
        <div style="margin-top: 6px; font-size: 12px; color: #909399">
          附件规则：单个 ≤10MB，最多 10 个，合计 ≤40MB；支持 jpg / jpeg / png / pdf / docx / xlsx
        </div>

        <div class="step-actions">
          <el-button @click="step = 0">上一步</el-button>
          <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
        </div>
      </template>

      <template v-if="step === 2">
        <el-result icon="success" title="提交成功" sub-title="资料已进入待审核状态，审核通过后可接收询价与订单">
          <template #extra>
            <div class="result-info">
              <p>申请编号：{{ result.applicationId }}</p>
              <p>供应商编号：{{ result.supplierId }}</p>
              <p>当前状态：{{ dictLabel(APPLICATION_STATUS, result.status) }}</p>
            </div>
            <el-button type="primary" @click="restart">再提交一家</el-button>
          </template>
        </el-result>
      </template>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { publicApply, publicCategories } from '@/api/linkshu/public'
import { APPLICATION_STATUS, dictLabel } from '@/utils/dict'

const MAX_FILE_SIZE = 10 * 1024 * 1024
const MAX_FILE_COUNT = 10
const MAX_TOTAL_SIZE = 40 * 1024 * 1024

const step = ref(0)
const submitting = ref(false)
const categories = ref([])
const result = ref({})
const extraFiles = ref([])
const extraFileList = ref([])

const form = reactive({
  name: '',
  unifiedCreditCode: '',
  legalRep: '',
  scale: '',
  province: '',
  city: '',
  address: '',
  contactName: '',
  contactPhone: '',
  contactEmail: '',
  applicantName: '',
  products: [],
  qualifications: []
})

function addProduct() {
  form.products.push({
    categoryId: '',
    materialName: '',
    spec: '',
    craft: '',
    capacity: '',
    moq: '',
    unit: '',
    refPrice: '',
    leadTimeDays: ''
  })
}

function addQualification() {
  form.qualifications.push({
    qualType: 'BUSINESS_LICENSE',
    certNo: '',
    issuer: '',
    validFrom: '',
    validUntil: '',
    file: null,
    fileName: ''
  })
}

function formatMB(bytes) {
  return (bytes / (1024 * 1024)).toFixed(1).replace(/\.0$/, '')
}

function attachmentFiles() {
  const files = []
  for (const row of form.qualifications) {
    if (row.file) files.push(row.file)
  }
  files.push(...extraFiles.value)
  return files
}

function validateNewFile(file, replacing = null) {
  if (!file) return false
  if (file.size > MAX_FILE_SIZE) {
    ElMessage.warning(`「${file.name}」超过单文件 10MB 限制`)
    return false
  }
  const current = attachmentFiles().filter((item) => item !== replacing)
  if (current.length + 1 > MAX_FILE_COUNT) {
    ElMessage.warning(`附件最多 ${MAX_FILE_COUNT} 个，请删减部分文件`)
    return false
  }
  const total = current.reduce((sum, item) => sum + item.size, 0) + file.size
  if (total > MAX_TOTAL_SIZE) {
    ElMessage.warning(`全部附件合计不能超过 40MB，当前选择后将达到 ${formatMB(total)} MB`)
    return false
  }
  return true
}

/**
 * 把用户友好的数字写法转成后端需要的数字：
 * - 可带千分位逗号、￥/¥ 前缀、元/人民币后缀
 * - 支持「万」或 w/W 后缀，例如 2万 → 20000、1.5w → 15000
 * - 交期等整数字段可带「天/日」后缀
 * 留空返回 null。
 */
function parseOptionalNumber(raw, label, options = {}) {
  if (raw === null || raw === undefined || String(raw).trim() === '') {
    return { value: null }
  }
  let text = String(raw).trim().replace(/[,，\s]/g, '')
  text = text.replace(/^[¥￥]/, '').replace(/人民币$/, '').replace(/元$/, '')
  if (options.integer) text = text.replace(/[天日]$/, '')
  let multiplier = 1
  if (/[万wW]$/.test(text)) {
    multiplier = 10000
    text = text.slice(0, -1)
  }
  if (!/^\d+(\.\d+)?$/.test(text)) {
    return { error: `${label}格式不正确，请填非负数字${options.integer ? '（整数）' : '，例如 20000 或 2万'}` }
  }
  let value = Number(text) * multiplier
  if (!Number.isFinite(value)) {
    return { error: `${label}数值过大或格式不正确` }
  }
  if (options.integer) {
    if (!Number.isInteger(value) || value <= 0) {
      return { error: `${label}请填正整数天数，例如 7` }
    }
    return { value }
  }
  value = Number(value.toFixed(6))
  if (options.positive ? value <= 0 : value < 0) {
    return { error: `${label}必须${options.positive ? '大于 0' : '不小于 0'}` }
  }
  return { value }
}

function pickQualFile(row, uploadFile) {
  const file = uploadFile.raw
  if (!file) return
  if (!validateNewFile(file, row.file || null)) return
  row.file = file
  row.fileName = file.name
}

function onExtraFileChange(uploadFile) {
  const file = uploadFile.raw
  if (!file) return
  if (!validateNewFile(file)) {
    // el-upload 会先把文件放进展示列表；校验失败时同步移除，避免看起来已选中但实际不会提交
    extraFileList.value = extraFileList.value.filter((item) => item.uid !== uploadFile.uid)
    return
  }
  extraFiles.value.push(file)
}

function onExtraFileRemove(uploadFile) {
  const file = uploadFile.raw
  if (file) extraFiles.value = extraFiles.value.filter((item) => item !== file)
}

function nextFromBase() {
  if (!form.name || !form.unifiedCreditCode || !form.contactName || !form.contactPhone || !form.contactEmail) {
    ElMessage.warning('请填写带星号的必填信息')
    return
  }
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(form.contactEmail)) {
    ElMessage.warning('联系邮箱格式不正确')
    return
  }
  if (!form.products.length) addProduct()
  if (!form.qualifications.length) addQualification()
  step.value = 1
}

async function submit() {
  const products = form.products.filter((item) => item.categoryId && item.materialName)
  if (!products.length) {
    ElMessage.warning('请至少填写一条可供品类')
    return
  }
  // 数字字段先规范化：支持「2万」「1.5w」「1,000」等写法，避免把带中文单位的字符串直接发给 BigDecimal
  const productPayload = []
  for (let i = 0; i < products.length; i += 1) {
    const item = products[i]
    const lineName = `第 ${i + 1} 行${item.materialName ? `「${item.materialName}」` : ''}`
    const moq = parseOptionalNumber(item.moq, `${lineName}的 MOQ`, { positive: true })
    if (moq.error) {
      ElMessage.warning(moq.error)
      return
    }
    const refPrice = parseOptionalNumber(item.refPrice, `${lineName}的参考价`, { positive: false })
    if (refPrice.error) {
      ElMessage.warning(refPrice.error)
      return
    }
    const leadTimeDays = parseOptionalNumber(item.leadTimeDays, `${lineName}的交期`, { integer: true })
    if (leadTimeDays.error) {
      ElMessage.warning(leadTimeDays.error)
      return
    }
    productPayload.push({
      categoryId: item.categoryId,
      materialName: item.materialName,
      spec: item.spec,
      craft: item.craft,
      capacity: item.capacity,
      moq: moq.value,
      unit: item.unit,
      refPrice: refPrice.value,
      leadTimeDays: leadTimeDays.value
    })
  }
  // 提交前再按最终附件集合校验一次：防止修改行/换文件后绕过前面的单次选择校验
  const attachedFiles = attachmentFiles()
  if (attachedFiles.length > MAX_FILE_COUNT) {
    ElMessage.warning(`附件最多 ${MAX_FILE_COUNT} 个，当前已选择 ${attachedFiles.length} 个`)
    return
  }
  const oversized = attachedFiles.find((item) => item.size > MAX_FILE_SIZE)
  if (oversized) {
    ElMessage.warning(`「${oversized.name}」超过单文件 10MB 限制`)
    return
  }
  const totalSize = attachedFiles.reduce((sum, item) => sum + item.size, 0)
  if (totalSize > MAX_TOTAL_SIZE) {
    ElMessage.warning(`全部附件合计不能超过 40MB，当前为 ${formatMB(totalSize)} MB，请压缩或删减后再提交`)
    return
  }
  const files = []
  const qualifications = form.qualifications
    .filter((item) => item.qualType)
    .map((item) => {
      let fileIndex = null
      if (item.file) {
        fileIndex = files.length
        files.push(item.file)
      }
      return {
        qualType: item.qualType,
        certNo: item.certNo,
        issuer: item.issuer,
        validFrom: item.validFrom || null,
        validUntil: item.validUntil || null,
        fileIndex
      }
    })
  extraFiles.value.forEach((file) => files.push(file))

  submitting.value = true
  try {
    const data = await publicApply(
      {
        ...form,
        products: productPayload,
        qualifications
      },
      files
    )
    result.value = data
    step.value = 2
  } finally {
    submitting.value = false
  }
}

function restart() {
  step.value = 0
  form.name = ''
  form.unifiedCreditCode = ''
  form.legalRep = ''
  form.scale = ''
  form.province = ''
  form.city = ''
  form.address = ''
  form.contactName = ''
  form.contactPhone = ''
  form.contactEmail = ''
  form.applicantName = ''
  form.products = []
  form.qualifications = []
  extraFiles.value = []
  extraFileList.value = []
}

onMounted(async () => {
  categories.value = await publicCategories()
})
</script>

<style scoped>
.step-actions {
  margin-top: 22px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.result-info {
  color: var(--art-gray-700);
  margin-bottom: 16px;
}

.result-info p {
  margin: 4px 0;
}
</style>
