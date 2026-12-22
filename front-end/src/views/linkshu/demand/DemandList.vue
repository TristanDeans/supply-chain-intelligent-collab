<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="需求单号/标题" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div style="flex: 1"></div>
        <el-button v-if="auth.hasPerm('demand:create')" type="primary" :icon="Plus" @click="openCreate">
          新建需求
        </el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="demandNo" label="需求单号" width="185" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="dictType(DEMAND_STATUS, row.status)">
              {{ dictLabel(DEMAND_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="deliveryAddress" label="收货地址" min-width="160" show-overflow-tooltip />
        <el-table-column label="期望交期" width="110">
          <template #default="{ row }">{{ date(row.expectedDeliveryDate) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="150">
          <template #default="{ row }">{{ datetime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/app/demands/${row.id}`)">详情</el-button>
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

    <el-dialog v-model="createVisible" title="新建采购需求" width="640px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="100" placeholder="例如：12 月紧固件补货" />
        </el-form-item>
        <el-form-item label="需求原文">
          <el-input
            v-model="form.rawText"
            type="textarea"
            :rows="6"
            placeholder="直接写自然语言，例如：下个月要 500 个 6204 轴承，先来 200 个，要能开票的"
          />
        </el-form-item>
        <el-form-item label="收货地址">
          <el-input v-model="form.deliveryAddress" placeholder="可留空，后续补" />
        </el-form-item>
        <el-form-item label="期望交期">
          <el-date-picker v-model="form.expectedDeliveryDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="createVisible = false">取消</el-button>
        <el-button :disabled="saving" @click="submitCreate">仅保存</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate(true)">
          {{ saving ? 'AI 正在解析需求并发起询价…' : '创建并启动 AI 采购' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { createDemand, pageDemands } from '@/api/linkshu/demand'
import { startAgent } from '@/api/linkshu/agent'
import { useAuthStore } from '@/stores/auth'
import { DEMAND_STATUS, dictLabel, dictOptions, dictType } from '@/utils/dict'
import { date, datetime } from '@/utils/format'

const auth = useAuthStore()
const router = useRouter()

const query = reactive({ keyword: '', status: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const statusOptions = dictOptions(DEMAND_STATUS)

const createVisible = ref(false)
const saving = ref(false)
const form = reactive({ title: '', rawText: '', deliveryAddress: '', expectedDeliveryDate: '' })

async function load() {
  loading.value = true
  try {
    const data = await pageDemands(query)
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

function openCreate() {
  form.title = ''
  form.rawText = ''
  form.deliveryAddress = ''
  form.expectedDeliveryDate = ''
  createVisible.value = true
}

async function submitCreate(startAgentAfter = false) {
  if (!form.title) {
    ElMessage.warning('请填写标题')
    return
  }
  if (!form.rawText) {
    ElMessage.warning('请填写需求原文')
    return
  }
  saving.value = true
  let id = null
  try {
    id = await createDemand({ ...form })
    createVisible.value = false
    if (startAgentAfter) {
      ElMessage.success('需求已创建，AI 正在启动询价流程…')
      try {
        const started = await startAgent(id, { deadlineHours: 72 })
        router.push(`/app/agent/${started.runId}`)
      } catch (e) {
        ElMessage.warning('需求已创建，但 AI 采购启动失败，已进入需求详情')
        router.push(`/app/demands/${id}`)
      }
    } else {
      ElMessage.success('需求已创建')
      router.push(`/app/demands/${id}`)
    }
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
