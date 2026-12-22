<template>
  <div class="page dash">
    <!-- 顶部欢迎条 -->
    <div class="dash-hero">
      <div class="hero-text">
        <h2>{{ greeting }}，{{ auth.displayName || '管理员' }}</h2>
        <p>{{ todayText }} · 当前有 <b>{{ todos.length }}</b> 项采购待办需要处理</p>
      </div>
      <div class="hero-actions">
        <el-button type="primary" @click="router.push('/app/demands')">
          <ArtSvgIcon icon="ri:file-add-line" class="btn-icon" />
          采购需求
        </el-button>
        <el-button @click="router.push('/app/orders')">
          <ArtSvgIcon icon="ri:file-paper-2-line" class="btn-icon" />
          采购订单
        </el-button>
      </div>
    </div>

    <!-- 指标卡 -->
    <div class="stat-grid">
      <div
        v-for="card in cards"
        :key="card.key"
        class="stat-card"
        :style="{ '--card-accent': card.color }"
        @click="card.to && router.push(card.to)"
      >
        <div class="stat-top">
          <span class="stat-icon">
            <ArtSvgIcon :icon="card.icon" />
          </span>
          <span class="stat-label">{{ card.label }}</span>
        </div>
        <div class="stat-value">{{ card.value }}</div>
        <div class="stat-foot">
          <span>查看明细</span>
          <ArtSvgIcon icon="ri:arrow-right-s-line" />
        </div>
      </div>
    </div>

    <!-- 待办 + 最近需求 -->
    <div class="panel-grid">
      <div class="page-card panel-card">
        <div class="panel-head">
          <div class="section-title">我的待办</div>
          <el-button link type="primary" @click="router.push('/app/todos')">全部待办</el-button>
        </div>
        <el-table :data="todos" size="default">
          <el-table-column prop="title" label="待办" min-width="170" />
          <el-table-column prop="poNo" label="订单号" width="170" />
          <el-table-column prop="detail" label="说明" min-width="200" show-overflow-tooltip />
          <el-table-column label="操作" width="90" align="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="router.push(`/app/orders/${row.poId}`)">处理</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无待办" :image-size="70" />
          </template>
        </el-table>
      </div>

      <div class="page-card panel-card">
        <div class="panel-head">
          <div class="section-title">最近采购需求</div>
          <el-button link type="primary" @click="router.push('/app/demands')">全部需求</el-button>
        </div>
        <el-table :data="demands" size="default">
          <el-table-column prop="demandNo" label="需求单号" min-width="160" />
          <el-table-column prop="title" label="标题" min-width="120" show-overflow-tooltip />
          <el-table-column label="状态" width="96" align="right">
            <template #default="{ row }">
              <el-tag size="small" :type="dictType(DEMAND_STATUS, row.status)">
                {{ dictLabel(DEMAND_STATUS, row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无需求" :image-size="70" />
          </template>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listOrderTodos } from '@/api/linkshu/order'
import { pageDemands } from '@/api/linkshu/demand'
import { pageInquiries } from '@/api/linkshu/inquiry'
import { pageOrders } from '@/api/linkshu/order'
import { pageSuppliers } from '@/api/linkshu/supplier'
import { listStock } from '@/api/linkshu/stock'
import { useAuthStore } from '@/stores/auth'
import { DEMAND_STATUS, dictLabel, dictType } from '@/utils/dict'

const router = useRouter()
const auth = useAuthStore()
const todos = ref([])
const demands = ref([])

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 星期${week}`
})

const cards = reactive([
  { key: 'parsed', label: '待评估需求', value: 0, to: '/app/demands', icon: 'ri:file-list-3-line', color: '#5D87FF' },
  { key: 'inquiry', label: '进行中询价', value: 0, to: '/app/inquiries', icon: 'ri:megaphone-line', color: '#0ea5e9' },
  { key: 'sent', label: '待供应商确认', value: 0, to: '/app/orders', icon: 'ri:file-paper-2-line', color: '#14b8a6' },
  { key: 'approval', label: '待二次确认', value: 0, to: '/app/todos', icon: 'ri:checkbox-circle-line', color: '#f59e0b' },
  { key: 'fallback', label: '待发替补', value: 0, to: '/app/todos', icon: 'ri:loop-left-line', color: '#ef4444' },
  { key: 'lowStock', label: '低库存物料', value: 0, to: '/app/stock', icon: 'ri:stack-line', color: '#22c55e' }
])

function setCard(key, value) {
  const card = cards.find((item) => item.key === key)
  if (card) card.value = value
}

async function loadAll() {
  const results = await Promise.allSettled([
    listOrderTodos(),
    pageDemands({ currentPage: 1, pageSize: 5 }),
    pageDemands({ currentPage: 1, pageSize: 1, status: 'PARSED' }),
    pageInquiries({ currentPage: 1, pageSize: 100 }),
    pageOrders({ currentPage: 1, pageSize: 1, status: 'SENT' }),
    pageOrders({ currentPage: 1, pageSize: 1, status: 'PENDING_APPROVAL' }),
    pageOrders({ currentPage: 1, pageSize: 1, status: 'EXPIRED' }),
    pageSuppliers({ currentPage: 1, pageSize: 1 }),
    listStock({})
  ])

  const [todoRes, demandRes, parsedRes, inquiryRes, sentRes, approvalRes, expiredRes, , stockRes] = results

  if (todoRes.status === 'fulfilled') todos.value = todoRes.value || []
  if (demandRes.status === 'fulfilled') demands.value = demandRes.value.datas || []
  if (parsedRes.status === 'fulfilled') setCard('parsed', parsedRes.value.total || 0)
  if (inquiryRes.status === 'fulfilled') {
    const active = (inquiryRes.value.datas || []).filter((item) =>
      ['SENT', 'PARTIAL', 'READY', 'CREATED'].includes(item.status)
    )
    setCard('inquiry', active.length)
  }
  if (sentRes.status === 'fulfilled') setCard('sent', sentRes.value.total || 0)
  if (approvalRes.status === 'fulfilled') setCard('approval', approvalRes.value.total || 0)
  if (expiredRes.status === 'fulfilled') setCard('fallback', expiredRes.value.total || 0)
  if (stockRes.status === 'fulfilled') {
    const low = (stockRes.value || []).filter((item) => Number(item.onHand || 0) < 10)
    setCard('lowStock', low.length)
  }
}

onMounted(loadAll)
</script>

<style scoped>
.dash-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
  padding: 22px 24px;
  border-radius: 16px;
  border: 1px solid var(--art-card-border);
  background:
    radial-gradient(ellipse 60% 140% at 100% 0%, color-mix(in srgb, var(--main-color, #5d87ff) 22%, transparent), transparent 70%),
    var(--default-box-color);
}

.hero-text h2 {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
  color: var(--art-gray-900);
}

.hero-text p {
  margin: 0;
  font-size: 13.5px;
  color: var(--art-gray-600);
}

.hero-text b {
  color: var(--el-color-primary);
}

.hero-actions {
  display: flex;
  gap: 10px;
}

.btn-icon {
  margin-right: 4px;
  font-size: 15px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
}

@media (max-width: 1500px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px 16px 14px;
  border-radius: 14px;
  border: 1px solid var(--art-card-border);
  background: var(--default-box-color);
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  border-color: color-mix(in srgb, var(--card-accent) 55%, transparent);
  box-shadow: 0 10px 24px color-mix(in srgb, var(--card-accent) 18%, transparent);
}

.stat-top {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stat-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  font-size: 20px;
  color: var(--card-accent);
  background: color-mix(in srgb, var(--card-accent) 14%, transparent);
}

.stat-label {
  font-size: 13.5px;
  color: var(--art-gray-600);
}

.stat-value {
  font-size: 30px;
  font-weight: 600;
  line-height: 1.1;
  color: var(--art-gray-900);
  font-variant-numeric: tabular-nums;
}

.stat-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--art-gray-500);
}

.panel-grid {
  display: grid;
  grid-template-columns: minmax(0, 14fr) minmax(0, 10fr);
  gap: 14px;
  margin-top: 16px;
}

@media (max-width: 1100px) {
  .panel-grid {
    grid-template-columns: 1fr;
  }
}

.panel-card {
  min-width: 0;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.panel-head .section-title {
  margin-bottom: 8px;
  border-left: none;
  padding-left: 0;
}
</style>