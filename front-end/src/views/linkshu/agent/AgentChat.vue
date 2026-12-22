<template>
  <div class="page agent-chat-page">
    <div class="chat-layout">
      <!-- 左侧：聊天窗口 -->
      <section class="page-card chat-main">
        <header class="chat-header">
          <div class="header-left">
            <div class="agent-avatar">
              <el-icon :size="22"><MagicStick /></el-icon>
            </div>
            <div class="header-info">
              <div class="header-title">
                链枢 AI 助手
                <el-tag size="small" type="success" effect="plain" round>在线</el-tag>
              </div>
              <div class="header-sub">问我库存、订单、供应商、报价与比选结果，也能一句话发起采购并跟到下单</div>
            </div>
          </div>
          <div class="header-actions">
            <el-button v-if="runId" size="small" :icon="View" @click="goFlow">完整流程</el-button>
            <el-button size="small" :icon="Plus" :disabled="busy" @click="resetSession">新对话</el-button>
          </div>
        </header>

        <div class="chat-body" ref="chatBody">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="msg-row"
            :class="msg.role === 'user' ? 'is-user' : 'is-ai'"
          >
            <div class="msg-avatar">{{ msg.role === 'user' ? '我' : 'AI' }}</div>
            <div class="msg-main">
              <div class="msg-meta">
                <span>{{ msg.role === 'user' ? (auth.displayName || '我') : '链枢 AI 助手' }}</span>
                <span class="msg-time">{{ msg.time }}</span>
              </div>

              <div class="msg-bubble" :class="{ 'is-user-bubble': msg.role === 'user', 'is-plain': msg.kind === 'text', 'is-streaming': msg.streaming }">
                <!-- 普通文字 -->
                <template v-if="msg.role === 'user' || msg.kind === 'text'">
                  <div class="pre-wrap">{{ msg.content }}</div>
                </template>

                <!-- 错误提示 -->
                <template v-else-if="msg.kind === 'error'">
                  <div class="err-title">
                    <el-icon><Warning /></el-icon>{{ msg.title || '流程未完成' }}
                  </div>
                  <div class="pre-wrap">{{ msg.content }}</div>
                  <div class="bubble-actions" v-if="flow?.demand?.id && msg.runRef === runId">
                    <el-button size="small" type="primary" plain @click="router.push(`/app/demands/${flow.demand.id}`)">去调整需求</el-button>
                  </div>
                </template>

                <!-- 询价卡片 -->
                <template v-else-if="msg.kind === 'inquiry'">
                  <div class="pre-wrap bubble-lead" v-if="msg.content">{{ msg.content }}</div>
                  <template v-if="flow && flow.inquiry && String(msg.inquiryId) === String(flow.inquiry.inquiry?.id)">
                    <div class="card-title-row">
                      <div class="card-title">
                        AI 询价进行中
                        <span class="muted">{{ flow.inquiry.inquiry?.inquiryNo }}</span>
                      </div>
                      <el-tag v-if="isWaitingQuotes" type="warning" effect="light" size="small">
                        等待报价 · {{ quoteDeadlineText }}
                      </el-tag>
                      <el-tag v-else type="info" size="small">{{ dictLabel(INQUIRY_STATUS, flow.inquiry.inquiry?.status) }}</el-tag>
                    </div>

                    <div class="inquiry-summary">
                      <div class="stat">
                        <span>受邀供应商</span>
                        <b>{{ flow.inquiry.totalCount }} 家</b>
                      </div>
                      <div class="stat">
                        <span>已收报价</span>
                        <b class="is-ok">{{ flow.inquiry.respondedCount }} / {{ flow.inquiry.totalCount }} 份</b>
                      </div>
                      <div class="stat">
                        <span>报价截止</span>
                        <b class="is-small">{{ datetime(flow.inquiry.inquiry?.deadline) }}</b>
                      </div>
                    </div>

                    <div class="supplier-list">
                      <div v-for="s in flow.inquiry.suppliers || []" :key="s.supplierId" class="supplier-row">
                        <div class="sup-main">
                          <div class="sup-name">
                            {{ s.supplierName }}
                            <el-tag size="small" :type="s.respondedAt ? 'success' : 'info'" effect="plain">
                              {{ s.respondedAt ? '已报价' : '未报价' }}
                            </el-tag>
                          </div>
                          <div class="sup-mail">
                            {{ s.supplierEmail || '未登记邮箱' }} · 询价邮件{{ dictLabel(SEND_STATUS, s.sendStatus || 'PENDING') }}
                          </div>
                        </div>
                        <div class="sup-quote" v-if="s.quoteTotal != null">
                          <b>{{ money(s.quoteTotal) }} 元</b>
                          <span v-if="s.quoteItems && s.quoteItems.length">
                            单价 {{ money(s.quoteItems[0].unitPrice) }} 元 · {{ s.quoteItems[0].deliveryDays || '-' }} 天
                          </span>
                        </div>
                        <div class="sup-quote muted" v-else>等待回价…</div>
                        <div class="sup-actions" v-if="isWaitingQuotes">
                          <el-button v-if="s.quoteUrl" link type="primary" :icon="CopyDocument" @click="copyText(s.quoteUrl)">复制报价链接</el-button>
                          <el-button
                            v-if="!s.respondedAt && auth.hasPerm('inquiry:create')"
                            size="small"
                            type="primary"
                            plain
                            @click="openManual(s.supplierId)"
                          >代录报价</el-button>
                        </div>
                      </div>
                    </div>

                    <div class="bubble-actions" v-if="isWaitingQuotes">
                      <el-button v-if="auth.hasPerm('inquiry:create')" size="small" plain :icon="Plus" @click="openManual('')">
                        代录其他供应商报价
                      </el-button>
                      <el-button
                        v-if="auth.hasPerm('inquiry:create')"
                        size="small"
                        type="success"
                        :loading="finishing"
                        :disabled="!flow.inquiry.respondedCount"
                        @click="handleFinishInquiry"
                      >
                        用已收 {{ flow.inquiry.respondedCount }} 份报价立即比价
                      </el-button>
                      <span class="tip muted">
                        {{ flow.inquiry.respondedCount ? '报价全到齐后 AI 也会自动比价' : '至少收到 1 份报价后才能提前比价' }}
                      </span>
                    </div>
                    <div class="closed-note" v-else>
                      本轮询价已结束（收到 {{ flow.inquiry.respondedCount }} 份报价），未报价供应商的链接已自动失效。
                    </div>
                  </template>
                  <template v-else>
                    <div class="hist-note">该轮询价已结束（{{ msg.inquiryNo || '历史询价' }}）。</div>
                  </template>
                </template>

                <!-- 比选报告卡片 -->
                <template v-else-if="msg.kind === 'report'">
                  <div class="pre-wrap bubble-lead" v-if="msg.content">{{ msg.content }}</div>
                  <template v-if="flow && msg.roundKey === roundKey">
                    <div class="card-title-row">
                      <div class="card-title">
                        <el-icon style="vertical-align: -2px; margin-right: 4px"><MagicStick /></el-icon>AI 比选报告与建议
                      </div>
                      <el-tag v-if="recommended" type="success" effect="dark" round size="small">
                        AI 推荐 · {{ recommended.supplierName }}
                      </el-tag>
                    </div>

                    <div class="rec-banner" v-if="recommended">
                      <div class="rec-main">
                        <span class="rec-rank">第 {{ recommended.rank }} 名</span>
                        <div>
                          <div class="rec-name">{{ recommended.supplierName }}</div>
                          <div class="rec-reason">{{ recommended.reason }}</div>
                        </div>
                      </div>
                      <div class="rec-nums">
                        <div>
                          <span>综合得分</span>
                          <b>{{ money(recommended.score, 1) }}</b>
                        </div>
                        <div>
                          <span>报价总额</span>
                          <b>{{ money(recommended.totalAmount) }} <small>元</small></b>
                        </div>
                      </div>
                    </div>

                    <div class="ai-conclusion" v-if="reportJson.decisionText">
                      <span class="tag">AI 结论</span>{{ reportJson.decisionText }}
                    </div>

                    <el-table :data="ranking" border size="small" style="margin-top: 12px">
                      <el-table-column label="排名" width="64" align="center">
                        <template #default="{ row }">
                          <span class="rank-pill" :class="{ 'is-first': Number(row.rank) === 1 }">{{ row.rank }}</span>
                        </template>
                      </el-table-column>
                      <el-table-column prop="supplierName" label="供应商" min-width="180" />
                      <el-table-column label="综合总分" width="96" align="right">
                        <template #default="{ row }"><b>{{ money(row.score, 1) }}</b></template>
                      </el-table-column>
                      <el-table-column label="报价总额" width="128" align="right">
                        <template #default="{ row }"><span class="amount">{{ money(row.totalAmount) }} 元</span></template>
                      </el-table-column>
                      <el-table-column label="标签" width="150">
                        <template #default="{ row }">
                          <el-tag v-if="String(row.supplierId) === String(result?.recommendedSupplierId)" type="success" size="small">AI 推荐</el-tag>
                          <el-tag v-if="poDraft && String(row.supplierId) === String(poDraft.supplierId)" type="primary" size="small" style="margin-left: 4px">最终成交</el-tag>
                        </template>
                      </el-table-column>
                    </el-table>

                    <template v-if="riskFlags.length">
                      <div class="risk-list">
                        <div class="risk-item" v-for="(risk, index) in riskFlags" :key="index">
                          <el-icon><Warning /></el-icon><span>{{ risk }}</span>
                        </div>
                      </div>
                    </template>

                    <div class="report-toggle-row">
                      <el-button link type="primary" @click="toggleReport(msg.id)">
                        {{ expandedReports[msg.id] ? '收起完整比选报告' : '查看完整比选报告' }}
                      </el-button>
                    </div>
                    <div v-if="expandedReports[msg.id]" class="md-body" v-html="reportHtml"></div>

                    <div class="decision-zone" v-if="isWaitingHuman">
                      <div class="decision-tip">看完建议，直接告诉我你的决定，或者点下面的快捷按钮：</div>
                      <div class="quick-actions">
                        <el-button type="primary" :icon="CircleCheck" :loading="deciding" @click="quickConfirm">
                          同意推荐并下单
                        </el-button>
                        <el-button
                          v-for="row in otherSuppliers"
                          :key="row.supplierId"
                          type="warning"
                          plain
                          :disabled="deciding"
                          @click="quickSelect(row)"
                        >选第 {{ row.rank }} 名「{{ row.supplierName }}」下单</el-button>
                        <el-button type="danger" plain :loading="deciding" @click="quickReject">驳回，重新询价</el-button>
                      </div>
                      <div class="warn-line" v-if="flow.autoSendAllowed === false">
                        当前账号没有发送订单权限（po:send）：确认后只生成订单草稿，需有权限的采购员到订单页发送。
                      </div>
                    </div>
                  </template>
                  <template v-else>
                    <div class="hist-report" v-if="msg.snapshot">
                      <div class="hist-line">推荐：<b>{{ msg.snapshot.recommendedName || '-' }}</b>（得分 {{ money(msg.snapshot.recommendedScore, 1) }}，报价 {{ money(msg.snapshot.recommendedAmount) }} 元）</div>
                      <div class="hist-line" v-for="row in msg.snapshot.ranking" :key="row.supplierId">
                        第 {{ row.rank }} 名 · {{ row.supplierName }} · 总分 {{ money(row.score, 1) }} · 报价 {{ money(row.totalAmount) }} 元
                      </div>
                    </div>
                    <div class="hist-note">该报告属于历史轮次，已失效。</div>
                  </template>
                </template>

                <!-- 采购订单卡片（快照渲染，切换新流程后仍可查看） -->
                <template v-else-if="msg.kind === 'order'">
                  <div class="pre-wrap bubble-lead" v-if="msg.content">{{ msg.content }}</div>
                  <template v-if="msg.order">
                    <div class="card-title-row">
                      <div class="card-title">
                        <el-icon style="vertical-align: -2px; margin-right: 4px"><CircleCheck /></el-icon>采购订单已生成
                      </div>
                      <el-tag :type="dictType(ORDER_STATUS, msg.order.status)" effect="dark" round size="small">
                        {{ dictLabel(ORDER_STATUS, msg.order.status) }}
                      </el-tag>
                    </div>
                    <div class="order-banner">
                      <div>
                        <div class="order-no">{{ msg.order.poNo }}</div>
                        <div class="order-sub">供应商：<b>{{ msg.order.supplierName || '-' }}</b> · 来源：AI 下单</div>
                      </div>
                      <div class="order-amount">
                        <span>订单总额</span>
                        <b>{{ money(msg.order.totalAmount) }} <small>{{ msg.order.currency || 'CNY' }}</small></b>
                      </div>
                    </div>
                    <div class="order-grid">
                      <div><span>供应商邮箱</span><b>{{ msg.order.supplierEmail || '-' }}</b></div>
                      <div><span>确认截止</span><b>{{ datetime(msg.order.confirmDeadline) }}</b></div>
                      <div><span>收货地址</span><b>{{ msg.order.shipToText }}</b></div>
                      <div>
                        <span>订单邮件</span>
                        <b :class="msg.order.emailStatus === 'SENT' ? 'is-ok' : ''">
                          {{ msg.order.emailStatus ? dictLabel(NOTIFY_STATUS, msg.order.emailStatus) : '未发送（草稿）' }}
                        </b>
                      </div>
                    </div>
                    <div class="order-items" v-if="msg.order.items && msg.order.items.length">
                      <div class="order-item-line" v-for="it in msg.order.items" :key="it.id">
                        <span>{{ it.materialName }} {{ it.spec }}</span>
                        <span>{{ qty(it.quantity) }} {{ it.unit }} × {{ money(it.unitPrice) }} 元 = <b>{{ money(it.lineTotal) }} 元</b></span>
                      </div>
                    </div>
                    <div class="order-mail-line" v-if="msg.order.emailSubject">
                      邮件主题：{{ msg.order.emailSubject }}
                    </div>
                    <div class="bubble-actions">
                      <el-button size="small" type="primary" plain @click="goFlowFor(msg.order.runId)">打开完整流程</el-button>
                      <el-button size="small" @click="router.push(`/app/orders/${msg.order.poId}`)">查看订单</el-button>
                    </div>
                  </template>
                </template>
              </div>
            </div>
          </div>

          <div v-if="busy && !streaming" class="msg-row is-ai">
            <div class="msg-avatar">AI</div>
            <div class="msg-main">
              <div class="msg-bubble typing">
                <span class="dot"></span><span class="dot"></span><span class="dot"></span>
                {{ busyText || 'AI 正在处理…' }}
              </div>
            </div>
          </div>
        </div>

        <footer class="chat-composer">
          <div v-if="!runId && !messages.some((m) => m.role === 'user')" class="suggest-row">
            <span class="muted">试试：</span>
            <button v-for="s in suggestions" :key="s" type="button" class="suggest-chip" :disabled="busy" @click="send(s)">
              {{ s }}
            </button>
          </div>
          <div class="composer-box">
            <el-input
              v-model="draft"
              type="textarea"
              :rows="2"
              resize="none"
              :disabled="busy"
              :placeholder="placeholder"
              @keydown.enter.exact.prevent="onSendKey"
            />
            <el-button type="primary" size="large" class="send-btn" :loading="busy" :disabled="!draft.trim() || busy" @click="send()">
              <el-icon style="margin-right: 4px"><Promotion /></el-icon>发送
            </el-button>
          </div>
          <div class="composer-tip">
            <span v-if="isWaitingHuman">告诉 AI 你的决定：同意推荐并下单 / 选第 2 名下单 / 驳回重新询价</span>
            <span v-else-if="isWaitingQuotes">报价阶段：可以代录报价或提前比价；也可以让我帮你开始新的采购</span>
            <span v-else-if="isCompleted">本轮采购已完成。可以继续问我系统数据，或输入新的采购需求开启下一轮</span>
            <span v-else>Enter 发送 · Shift + Enter 换行{{ runId ? '' : ' · 可问库存、订单、供应商等，也可一句话发起采购' }}</span>
          </div>
        </footer>
      </section>

      <!-- 右侧：流程实时侧栏 -->
      <aside class="chat-side">
        <div class="page-card side-card" v-if="flow">
          <div class="side-head">
            <span class="side-title">当前采购流程</span>
            <el-tag size="small" :type="dictType(RUN_STATUS, run.status)" effect="light">
              {{ dictLabel(RUN_STATUS, run.status) }}
            </el-tag>
          </div>
          <div class="side-demand-title">{{ demand.title || '采购需求' }}</div>
          <div class="side-demand-no">{{ demand.demandNo || '-' }}</div>
          <div class="side-items" v-if="demand.items && demand.items.length">
            <span class="side-item-chip" v-for="it in demand.items" :key="it.id">
              {{ it.materialName }} {{ it.spec }} · {{ qty(it.quantity) }}{{ it.unit }}
            </span>
          </div>

          <div class="side-steps">
            <div v-for="(st, index) in sideStages" :key="index" class="side-step" :class="st.state">
              <div class="step-dot">
                <el-icon v-if="st.state === 'done'" :size="13"><CircleCheck /></el-icon>
                <el-icon v-else-if="st.state === 'failed'" :size="13"><Warning /></el-icon>
                <span v-else>{{ index + 1 }}</span>
              </div>
              <div class="step-info">
                <div class="step-label">{{ st.label }}</div>
                <div class="step-sub">{{ st.sub }}</div>
              </div>
            </div>
          </div>

          <div class="side-kv" v-if="isWaitingQuotes || isWaitingHuman || isCompleted">
            <div class="kv-row">
              <span>询价进度</span>
              <b>{{ inquiry?.respondedCount ?? 0 }} / {{ inquiry?.totalCount ?? 0 }} 份报价</b>
            </div>
            <div class="kv-row" v-if="recommended">
              <span>AI 推荐</span>
              <b class="is-primary">{{ recommended.supplierName }}</b>
            </div>
            <div class="kv-row" v-if="poDraft">
              <span>采购订单</span>
              <b class="is-primary">{{ poDraft.poNo }} · {{ dictLabel(ORDER_STATUS, poDraft.status) }}</b>
            </div>
          </div>

          <div class="side-actions">
            <el-button type="primary" plain :icon="View" @click="goFlow">打开完整流程工作台</el-button>
            <el-button v-if="demand.id" size="small" @click="router.push(`/app/demands/${demand.id}`)">需求详情</el-button>
          </div>
        </div>

        <div class="page-card side-card guide-card" v-else>
          <div class="side-title">AI 能帮你做什么</div>
          <div class="guide-list">
            <div class="guide-item"><span class="g-num">1</span><div><b>听懂需求并建单</b><p>一句话描述物料、规格、数量和交期，AI 自动解析并创建采购需求。</p></div></div>
            <div class="guide-item"><span class="g-num">2</span><div><b>找供应商并发询价</b><p>按品类和资质筛选合格供应商，自动发送带报价链接的询价邮件。</p></div></div>
            <div class="guide-item"><span class="g-num">3</span><div><b>收报价、比价给建议</b><p>汇总供应商报价或代录电话报价，六维评分并生成比选报告。</p></div></div>
            <div class="guide-item"><span class="g-num">4</span><div><b>听你的决策去下单</b><p>你说“同意推荐”或“选第 2 名”，AI 自动生成采购订单并发送订单邮件。</p></div></div>
          </div>
        </div>
      </aside>
    </div>

    <!-- 代录报价 -->
    <el-dialog v-model="manualVisible" title="代录供应商报价（电话 / 微信 / 线下）" width="820px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="供应商">
          <el-select v-model="manual.supplierId" placeholder="选择受邀供应商" style="width: 360px">
            <el-option
              v-for="s in inquiry?.suppliers || []"
              :key="s.supplierId"
              :label="`${s.supplierName}${s.respondedAt ? '（已报价）' : ''}`"
              :value="s.supplierId"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <el-table :data="manual.items" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="120" />
        <el-table-column prop="spec" label="规格" width="100" />
        <el-table-column label="数量" width="90">
          <template #default="{ row }">{{ qty(row.quantity) }} {{ row.unit }}</template>
        </el-table-column>
        <el-table-column label="含税单价（元）" width="140">
          <template #default="{ row }"><el-input v-model="row.unitPrice" placeholder="必填" /></template>
        </el-table-column>
        <el-table-column label="可供数量" width="120">
          <template #default="{ row }"><el-input v-model="row.availableQty" placeholder="可空" /></template>
        </el-table-column>
        <el-table-column label="交期（天）" width="105">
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
        <el-button type="primary" :loading="savingManual" @click="submitManual">提交报价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { marked } from 'marked'
import {
  CircleCheck,
  CopyDocument,
  MagicStick,
  Plus,
  Promotion,
  View,
  Warning
} from '@element-plus/icons-vue'
import { decideAgent, finishInquiryEarly, getAgentFlow, startAgent, streamAgentChat } from '@/api/linkshu/agent'
import { createDemand } from '@/api/linkshu/demand'
import { manualQuote } from '@/api/linkshu/inquiry'
import { useAuthStore } from '@/stores/auth'
import { INQUIRY_STATUS, NOTIFY_STATUS, ORDER_STATUS, RUN_STATUS, SEND_STATUS, dictLabel, dictType } from '@/utils/dict'
import { countdown, datetime, money, parseJson, qty } from '@/utils/format'

marked.setOptions({ gfm: true, breaks: true })

const router = useRouter()
const auth = useAuthStore()

const STORAGE_KEY = 'linkshu-agent-chat-v1'

const chatBody = ref(null)
const messages = ref([])
const draft = ref('')
const runId = ref(null)
const flow = ref(null)
const busy = ref(false)
const streaming = ref(false)
const busyText = ref('')
const deciding = ref(false)
const finishing = ref(false)
const savingManual = ref(false)
const manualVisible = ref(false)
const now = ref(Date.now())
const expandedReports = reactive({})

let msgSeq = 1
let clockTimer = null
let pollTimer = null

const suggestions = [
  '现在库存还有多少？',
  '目前有哪些采购订单？',
  '供应商评级情况怎么样？',
  '采购 500 个 M8 螺栓，12 天内送到四川民族学院'
]

const manual = reactive({
  supplierId: '',
  items: [],
  taxIncluded: true,
  deliveryDays: 7,
  paymentTerms: '月结 30 天',
  freightIncluded: true,
  freightAmount: '',
  moq: '',
  remark: ''
})

const run = computed(() => flow.value?.run || {})
const demand = computed(() => flow.value?.demand || {})
const inquiry = computed(() => flow.value?.inquiry || null)
const result = computed(() => flow.value?.result || null)
const logs = computed(() => flow.value?.logs || [])
const poDraft = computed(() => flow.value?.poDraft || null)
const notifications = computed(() => flow.value?.notifications || [])

const isWaitingQuotes = computed(() => run.value.status === 'WAITING_QUOTES')
const isWaitingHuman = computed(() => run.value.status === 'WAITING_HUMAN')
const isCompleted = computed(() => run.value.status === 'COMPLETED')
const polling = computed(() => ['RUNNING', 'WAITING_QUOTES'].includes(run.value.status))

const ranking = computed(() => {
  const data = parseJson(result.value?.ranking, [])
  return Array.isArray(data) ? data : []
})

const recommended = computed(() => {
  if (!ranking.value.length) return null
  return ranking.value.find((row) => String(row.supplierId) === String(result.value?.recommendedSupplierId)) || ranking.value[0]
})

const otherSuppliers = computed(() =>
  ranking.value.filter((row) => String(row.supplierId) !== String(result.value?.recommendedSupplierId))
)

const reportJson = computed(() => parseJson(result.value?.reportJson, {}) || {})

const riskFlags = computed(() => {
  const data = parseJson(result.value?.riskFlags, [])
  if (!Array.isArray(data)) return []
  return data.map((item) => {
    if (typeof item === 'string') return item
    if (item && typeof item === 'object') {
      if (item.supplierName && item.message) return `${item.supplierName}：${item.message}`
      return item.message || JSON.stringify(item)
    }
    return String(item)
  })
})

const reportHtml = computed(() => {
  const text = result.value?.reportMd
  if (!text) return '<p class="muted">报告生成中…</p>'
  try {
    return marked.parse(text)
  } catch (e) {
    return `<pre>${String(text).replace(/</g, '&lt;')}</pre>`
  }
})

const quoteDeadlineText = computed(() => {
  now.value
  return countdown(inquiry.value?.inquiry?.deadline) || '-'
})

const placeholder = computed(() => {
  if (busy.value) return 'AI 正在处理，请稍候…'
  if (isWaitingHuman.value) return '直接说出你的决定，例如：同意推荐并下单 / 选第 2 名下单 / 驳回重新询价'
  if (isWaitingQuotes.value) return '等待报价中，可操作上方卡片；也可以继续输入…'
  if (isCompleted.value || ['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(run.value.status)) {
    return '继续问我系统数据，或输入新的采购需求开启新一轮采购流程…'
  }
  return '问我库存、订单、供应商等系统问题，或直接描述采购物料、数量和交期…'
})

function roundKeyOf(data) {
  if (!data) return ''
  const list = data.logs || []
  for (let i = list.length - 1; i >= 0; i -= 1) {
    if (list[i].agentName === 'compare_quotes') return `log-${list[i].id || i}`
  }
  return `res-${data.result?.updatedAt || data.result?.id || data.run?.updatedAt || data.run?.id || ''}`
}

const roundKey = computed(() => (flow.value ? roundKeyOf(flow.value) : ''))

const sideStages = computed(() => {
  if (!flow.value) return []
  const status = run.value.status
  const list = logs.value
  const hasSuccess = (name) => list.some((l) => l.agentName === name && ['SUCCESS', 'SKIPPED'].includes(l.status))
  const hasLog = (name) => list.some((l) => l.agentName === name)
  const failed = ['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(status)
  const hasInq = Boolean(inquiry.value?.inquiry)
  const steps = []

  steps.push({
    label: '解析需求',
    sub: hasSuccess('parse_demand') ? '提取物料、规格与数量' : '理解你的采购需求',
    state: hasSuccess('parse_demand') ? 'done' : failed ? 'failed' : 'active'
  })

  let s2 = 'pending'
  if (status === 'NO_SUPPLIER') s2 = 'failed'
  else if (hasSuccess('verify_qualifications') || hasSuccess('create_inquiry')) s2 = 'done'
  else if (hasLog('retrieve_candidates') || status === 'RUNNING') s2 = 'active'
  steps.push({
    label: '检索合格供应商',
    sub: s2 === 'done' ? `筛出 ${inquiry.value?.totalCount ?? '-'} 家合格供应商` : '按品类、资质与物料匹配',
    state: s2
  })

  let s3 = 'pending'
  if (status === 'NO_SUPPLIER') s3 = 'pending'
  else if (hasSuccess('create_inquiry') || hasInq) s3 = 'done'
  else if (status === 'RUNNING' && hasSuccess('verify_qualifications')) s3 = 'active'
  steps.push({
    label: '发送询价邮件',
    sub: s3 === 'done' ? (hasInq ? `${inquiry.value.totalCount} 家已发送` : '已发送') : '向合格供应商发询价邮件',
    state: s3
  })

  let s4 = 'pending'
  let sub4 = '等待供应商回价'
  if (status === 'WAITING_QUOTES' || (status === 'RUNNING' && hasInq)) {
    s4 = 'active'
    sub4 = `${inquiry.value?.respondedCount || 0} / ${inquiry.value?.totalCount || 0} 家已回价`
  } else if (['WAITING_HUMAN', 'COMPLETED'].includes(status) || hasSuccess('compare_quotes')) {
    s4 = 'done'
    sub4 = `收到 ${inquiry.value?.respondedCount ?? 0} 份报价`
  }
  if (failed && hasInq) s4 = 'failed'
  steps.push({ label: '收取供应商报价', sub: sub4, state: s4 })

  let s5 = 'pending'
  let sub5 = '六维评分 · 生成报告'
  if (hasSuccess('compare_quotes') || ['WAITING_HUMAN', 'COMPLETED'].includes(status)) {
    s5 = 'done'
    sub5 = recommended.value ? `推荐 ${recommended.value.supplierName}` : '比选报告已生成'
  } else if (status === 'RUNNING' && hasInq) {
    s5 = 'active'
    sub5 = 'AI 正在比价、写报告…'
  }
  if (status === 'NEED_MANUAL' && hasInq) s5 = 'failed'
  steps.push({ label: '比价并给出建议', sub: sub5, state: s5 })

  let s6 = 'pending'
  let sub6 = '等你拍板后自动下单'
  if (status === 'WAITING_HUMAN') {
    s6 = 'active'
    sub6 = '等待你告诉 AI 决定'
  } else if (status === 'COMPLETED') {
    s6 = 'done'
    sub6 = poDraft.value ? `${poDraft.value.poNo} · ${dictLabel(ORDER_STATUS, poDraft.value.status)}` : '已完成'
  }
  steps.push({ label: '决策、下单与发邮件', sub: sub6, state: s6 })
  return steps
})

function nowTime() {
  return new Date().toLocaleTimeString('zh-CN', { hour12: false, hour: '2-digit', minute: '2-digit' })
}

async function scrollToBottom() {
  await nextTick()
  if (chatBody.value) chatBody.value.scrollTop = chatBody.value.scrollHeight
}

function saveSession() {
  try {
    sessionStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ runId: runId.value, messages: messages.value })
    )
  } catch (e) {
    /* ignore quota errors */
  }
}

function appendMessage(msg) {
  const item = { id: `m-${Date.now()}-${msgSeq++}`, time: nowTime(), ...msg }
  messages.value.push(item)
  // 返回 reactive proxy，流式追加 content 时才能触发视图更新
  const reactiveItem = messages.value[messages.value.length - 1]
  saveSession()
  scrollToBottom()
  setTimeout(scrollToBottom, 300)
  return reactiveItem
}

function toggleReport(id) {
  expandedReports[id] = !expandedReports[id]
}

function onSendKey(e) {
  if (e && e.isComposing) return
  send()
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

async function waitFlow(id, predicate, timeoutSec = 60, interval = 1000) {
  const deadline = Date.now() + timeoutSec * 1000
  let data = null
  while (Date.now() < deadline) {
    try {
      data = await getAgentFlow(id)
    } catch (e) {
      data = null
    }
    if (data && predicate(data)) return data
    await sleep(interval)
  }
  return data
}

function buildInquiryIntro(data) {
  const items = data?.demand?.items || []
  const itemStr = items
    .map((i) => `${i.materialName}${i.spec ? ' ' + i.spec : ''} ${qty(i.quantity)}${i.unit || ''}`)
    .join('、')
  const suppliers = data?.inquiry?.suppliers || []
  const names = suppliers.map((s) => s.supplierName).filter(Boolean).join('、')
  return [
    `已为你创建采购需求「${data?.demand?.title || '采购需求'}」（${data?.demand?.demandNo || '-'}），AI 解析出 ${items.length} 项物料${itemStr ? '：' + itemStr : ''}。`,
    `已完成候选检索和资质校验，筛出 ${data?.inquiry?.totalCount ?? suppliers.length} 家合格供应商${names ? '：' + names : ''}，并已发出询价邮件。`,
    `报价截止时间：${datetime(data?.inquiry?.inquiry?.deadline)}。你可以把报价链接发给供应商填写，也可以直接点下方「代录报价」录入电话/线下报价；收到报价后让我立即比价即可。`
  ].join('\n')
}

function buildReportSnapshot(data) {
  const rank = parseJson(data?.result?.ranking, [])
  const rows = Array.isArray(rank) ? rank : []
  const recId = data?.result?.recommendedSupplierId
  const rec = rows.find((r) => String(r.supplierId) === String(recId)) || rows[0] || null
  const rj = parseJson(data?.result?.reportJson, {}) || {}
  return {
    ranking: rows.map((r) => ({
      rank: r.rank,
      supplierId: String(r.supplierId),
      supplierName: r.supplierName,
      score: r.score,
      totalAmount: r.totalAmount,
      reason: r.reason
    })),
    recommendedId: recId == null ? null : String(recId),
    recommendedName: rec?.supplierName || '',
    recommendedScore: rec?.score ?? null,
    recommendedAmount: rec?.totalAmount ?? null,
    decisionText: rj.decisionText || ''
  }
}

function shipToTextOf(po) {
  const raw = parseJson(po?.shipTo, null)
  const fallbackAddr = demand.value.deliveryAddress || '-'
  if (!raw) return fallbackAddr
  if (typeof raw === 'string') return raw
  return raw.address || raw.deliveryAddress || fallbackAddr
}

function buildOrderSnapshot(data) {
  const po = data.poDraft
  if (!po) return null
  const mails = (data.notifications || []).filter((n) => String(n.bizType || '').startsWith('PO_'))
  const latestSend = [...mails].reverse().find((n) => n.bizType === 'PO_SEND') || mails[mails.length - 1] || null
  return {
    runId: data.run?.id,
    poId: po.id,
    poNo: po.poNo,
    status: po.status,
    supplierName: po.supplierName,
    totalAmount: po.totalAmount,
    currency: po.currency || 'CNY',
    confirmDeadline: po.confirmDeadline,
    supplierEmail: data.poSupplierEmail,
    shipToText: shipToTextOf(po),
    items: JSON.parse(JSON.stringify(po.items || [])),
    emailStatus: latestSend?.status || null,
    emailSubject: latestSend?.subject || ''
  }
}

function onInquiryReady(data) {
  const inq = data?.inquiry
  if (!inq || !inq.inquiry) return
  const iid = String(inq.inquiry.id)
  if (messages.value.some((m) => m.kind === 'inquiry' && String(m.inquiryId) === iid)) return
  appendMessage({
    role: 'assistant',
    kind: 'inquiry',
    inquiryId: iid,
    inquiryNo: inq.inquiry.inquiryNo,
    content: buildInquiryIntro(data)
  })
}

function onReportReady(data) {
  if (!data) return
  const key = roundKeyOf(data)
  if (messages.value.some((m) => m.kind === 'report' && String(m.roundKey) === String(key))) return
  const rec = buildReportSnapshot(data)
  if (!rec.ranking.length && !data.result?.reportMd) return
  appendMessage({
    role: 'assistant',
    kind: 'report',
    roundKey: key,
    content: '比选完成，AI 已生成比选报告与推荐建议：',
    snapshot: rec
  })
}

function onOrderReady(data) {
  const po = data?.poDraft
  if (!po) return
  if (messages.value.some((m) => m.kind === 'order' && String(m.poId) === String(po.id))) return
  const order = buildOrderSnapshot(data)
  appendMessage({
    role: 'assistant',
    kind: 'order',
    poId: String(po.id),
    content: '',
    order
  })
}

function onFlowError(data) {
  const status = data?.run?.status
  if (!['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(status)) return
  const errText = data.run.errorMsg || '请调整需求后重试。'
  if (messages.value.some((m) => m.kind === 'error' && String(m.runRef) === String(runId.value) && m.content === errText)) return
  appendMessage({
    role: 'assistant',
    kind: 'error',
    runRef: runId.value,
    title: status === 'NO_SUPPLIER' ? '没有找到合格供应商' : status === 'NEED_MANUAL' ? '流程需要人工处理' : 'AI 流程执行失败',
    content: errText
  })
}

function ensureStageBubbles(data) {
  if (!data) return
  const st = data.run?.status
  if (['WAITING_QUOTES', 'RUNNING'].includes(st)) {
    if (data.inquiry) onInquiryReady(data)
  }
  if (['WAITING_HUMAN', 'COMPLETED'].includes(st)) onReportReady(data)
  if (st === 'COMPLETED') onOrderReady(data)
  if (['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(st)) onFlowError(data)
}

function copyText(text) {
  if (!text) return
  const fallback = () => {
    try {
      const input = document.createElement('textarea')
      input.value = text
      input.style.position = 'fixed'
      input.style.opacity = '0'
      document.body.appendChild(input)
      input.select()
      document.execCommand('copy')
      document.body.removeChild(input)
      ElMessage.success('报价链接已复制')
    } catch (e) {
      ElMessage.warning('复制失败，请手动复制链接')
    }
  }
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(text).then(() => ElMessage.success('报价链接已复制')).catch(fallback)
  } else {
    fallback()
  }
}

function openManual(supplierId) {
  if (!inquiry.value) return
  const suppliers = inquiry.value.suppliers || []
  manual.supplierId = supplierId || suppliers.find((s) => !s.respondedAt)?.supplierId || ''
  manual.deliveryDays = 7
  manual.paymentTerms = '月结 30 天'
  manual.taxIncluded = true
  manual.freightIncluded = true
  manual.freightAmount = ''
  manual.moq = ''
  manual.remark = ''
  const sourceItems = inquiry.value.items || demand.value.items || []
  manual.items = sourceItems.map((item) => ({
    demandItemId: item.id,
    materialName: item.materialName,
    spec: item.spec,
    quantity: item.quantity,
    unit: item.unit,
    unitPrice: '',
    availableQty: '',
    deliveryDays: 7,
    inStock: true
  }))
  manualVisible.value = true
}

async function submitManual() {
  if (!manual.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  if (manual.items.some((item) => item.unitPrice === '' || item.unitPrice == null)) {
    ElMessage.warning('请为每行物料填写含税单价')
    return
  }
  const inqId = inquiry.value?.inquiry?.id
  if (!inqId) return
  const supplier = (inquiry.value?.suppliers || []).find((s) => String(s.supplierId) === String(manual.supplierId))
  const firstPrice = manual.items[0]?.unitPrice
  const deliveryDays = manual.deliveryDays
  savingManual.value = true
  try {
    await manualQuote(inqId, {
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
          deliveryDays: manual.deliveryDays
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
    manualVisible.value = false
    let data = await getAgentFlow(runId.value)
    if (data.run?.status === 'WAITING_QUOTES' && data.inquiry?.respondedCount >= data.inquiry?.totalCount) {
      const next = await waitFlow(runId.value, (f) => !['WAITING_QUOTES', 'RUNNING'].includes(f.run.status), 25)
      if (next) data = next
    }
    flow.value = data
    const cnt = data.inquiry?.respondedCount ?? 0
    const total = data.inquiry?.totalCount ?? 0
    let text = `已代录【${supplier?.supplierName || '供应商'}】的报价：含税单价 ${money(firstPrice)} 元，交期 ${deliveryDays} 天。当前已收到 ${cnt}/${total} 份报价。`
    if (data.run?.status === 'WAITING_HUMAN') {
      text += '\n报价已齐，AI 已自动完成比价并生成报告。'
    } else {
      text += '\n如果这已经是你要的全部报价，可以告诉我“提前比价”，我就用已收到的报价立即出报告。'
    }
    appendMessage({ role: 'assistant', kind: 'text', content: text })
    ensureStageBubbles(data)
    saveSession()
  } catch (e) {
    appendMessage({
      role: 'assistant',
      kind: 'error',
      title: '代录报价失败',
      runRef: runId.value,
      content: e?.message || '请稍后重试'
    })
  } finally {
    savingManual.value = false
  }
}

async function handleFinishInquiry() {
  await finishInquiryAction(true)
}

async function finishInquiryAction(appendUser = true) {
  if (finishing.value || busy.value) return
  const responded = inquiry.value?.respondedCount || 0
  if (!responded) {
    appendMessage({ role: 'assistant', kind: 'text', content: '还没有收到任何供应商报价，至少需要 1 份报价才能比价。可以先点「代录报价」录入一份线下/电话报价。' })
    return
  }
  if (appendUser) {
    appendMessage({ role: 'user', kind: 'text', content: `用已收到的 ${responded} 份报价提前比价` })
  }
  finishing.value = true
  busy.value = true
  busyText.value = 'AI 正在用已收到的报价比价并生成报告…'
  try {
    await finishInquiryEarly(runId.value)
    const data = await waitFlow(
      runId.value,
      (f) => ['WAITING_HUMAN', 'COMPLETED', 'FAILED', 'NEED_MANUAL', 'NO_SUPPLIER'].includes(f.run.status),
      50
    )
    if (data) {
      flow.value = data
      if (['WAITING_HUMAN', 'COMPLETED'].includes(data.run.status)) {
        onReportReady(data)
        if (data.run.status === 'COMPLETED') onOrderReady(data)
      } else if (['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(data.run.status)) {
        onFlowError(data)
      } else {
        appendMessage({ role: 'assistant', kind: 'text', content: '已提交提前比价，AI 还在生成报告，请再稍等几秒…' })
      }
      saveSession()
    }
  } catch (e) {
    appendMessage({
      role: 'assistant',
      kind: 'error',
      title: '提前比价失败',
      runRef: runId.value,
      content: e?.message || '请稍后重试'
    })
  } finally {
    finishing.value = false
    busy.value = false
    busyText.value = ''
    scrollToBottom()
  }
}

async function handleDecision(text, hint, displayText) {
  if (!runId.value || deciding.value) return
  const content = (text || '').trim()
  if (!content) return
  appendMessage({ role: 'user', kind: 'text', content: displayText || content })
  deciding.value = true
  busy.value = true
  busyText.value = 'AI 正在理解你的决定并执行…'
  try {
    const res = await decideAgent(runId.value, hint ? { text: content, hint } : { text: content })
    const reply = res.reply || (res.intent === 'UNCLEAR' ? '我没太理解你的决定，可以换个说法再说一次。' : '已收到你的决定。')
    appendMessage({ role: 'assistant', kind: 'text', content: reply })

    if (res.intent === 'REJECT') {
      busyText.value = 'AI 正在重新检索供应商并发起新一轮询价…'
      const data = await waitFlow(
        runId.value,
        (f) => ['WAITING_QUOTES', 'WAITING_HUMAN', 'FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(f.run.status),
        70
      )
      if (data) {
        flow.value = data
        ensureStageBubbles(data)
        saveSession()
      }
    } else if (res.intent !== 'UNCLEAR') {
      const data = await getAgentFlow(runId.value)
      flow.value = data
      if (data.poDraft) onOrderReady(data)
      ensureStageBubbles(data)
      saveSession()
    } else {
      const data = await getAgentFlow(runId.value)
      flow.value = data
      saveSession()
    }
  } catch (e) {
    appendMessage({
      role: 'assistant',
      kind: 'error',
      title: '处理决策失败',
      runRef: runId.value,
      content: e?.message || '请稍后重试'
    })
  } finally {
    deciding.value = false
    busy.value = false
    busyText.value = ''
    scrollToBottom()
  }
}

function quickConfirm() {
  handleDecision('同意推荐并下单', 'CONFIRM', '同意推荐并下单')
}

function quickSelect(row) {
  if (!row) return
  handleDecision(`选择【${row.supplierName}】下单`, 'SELECT', `选第 ${row.rank} 名「${row.supplierName}」下单`)
}

function quickReject() {
  handleDecision('驳回，重新询价', 'REJECT', '驳回，重新询价')
}

function collectPlainHistory() {
  return messages.value
    .filter((m) => m.kind === 'text' && (m.role === 'user' || m.role === 'assistant') && m.content)
    .map((m) => ({ role: m.role, content: String(m.content).slice(0, 2000) }))
    .slice(-10)
}

async function handleFreeChat(text, history) {
  busy.value = true
  streaming.value = false
  busyText.value = 'AI 正在理解你的问题…'
  let action = null
  let bubble = null
  let doneInfo = null
  let lastScrollAt = 0

  const ensureBubble = () => {
    if (bubble) return bubble
    streaming.value = true
    bubble = appendMessage({ role: 'assistant', kind: 'text', content: '', streaming: true })
    return bubble
  }

  try {
    doneInfo = await streamAgentChat({ message: text, history: history || [] }, {
      onMeta(meta) {
        action = meta?.action || null
        busyText.value = action === 'CREATE_PROCUREMENT' ? '正在识别采购需求…' : 'AI 正在思考…'
      },
      onTool(tool) {
        if (tool?.phase === 'start') busyText.value = 'AI 正在查询系统数据…'
        else busyText.value = 'AI 正在整理回答…'
      },
      onDelta(delta) {
        if (!delta || action === 'CREATE_PROCUREMENT') return
        const target = ensureBubble()
        target.content += delta
        const now = Date.now()
        if (now - lastScrollAt > 80) {
          lastScrollAt = now
          scrollToBottom()
        }
      },
      onDone(info) {
        doneInfo = info
        if (info?.action) action = info.action
      }
    })

    if (action === 'CREATE_PROCUREMENT') {
      busy.value = false
      busyText.value = ''
      await startNewFlow(text)
      return
    }
    if (!doneInfo) {
      throw new Error('AI 助手连接中断，请重试')
    }
    if (!bubble && doneInfo.reply) {
      bubble = ensureBubble()
      bubble.content = doneInfo.reply
    }
    if (bubble) {
      bubble.streaming = false
      if (!bubble.content) bubble.content = '我暂时没有整理出可靠答案，请换个问法再试一次。'
    }
    saveSession()
  } catch (e) {
    if (bubble) bubble.streaming = false
    appendMessage({
      role: 'assistant',
      kind: 'error',
      title: 'AI 助手暂时无法回答',
      content: e?.message || '请稍后重试'
    })
  } finally {
    if (bubble) bubble.streaming = false
    streaming.value = false
    busy.value = false
    busyText.value = ''
    saveSession()
    scrollToBottom()
  }
}

async function startNewFlow(text) {
  busy.value = true
  busyText.value = 'AI 正在创建采购需求、解析明细并检索供应商…'
  try {
    const title = text.replace(/\s+/g, ' ').trim().slice(0, 26)
    const demandId = await createDemand({ rawText: text, title })
    const started = await startAgent(demandId, { deadlineHours: 12 })
    runId.value = started.runId
    flow.value = null
    const data = await waitFlow(started.runId, (f) => f?.run && !['RUNNING', 'PENDING'].includes(f.run.status), 70, 1000)
    if (!data) {
      throw new Error('AI 流程启动超时，请稍后到「AI 采购流程」查看')
    }
    flow.value = data
    const st = data.run.status
    if (st === 'WAITING_QUOTES') {
      ensureStageBubbles(data)
    } else if (st === 'WAITING_HUMAN' || st === 'COMPLETED') {
      ensureStageBubbles(data)
    } else if (['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(st)) {
      ensureStageBubbles(data)
    } else if (st === 'RUNNING') {
      if (data.inquiry) onInquiryReady(data)
      else appendMessage({ role: 'assistant', kind: 'text', content: 'AI 正在检索合格供应商并发送询价邮件，请稍等片刻，我会自动更新进度…' })
    }
    saveSession()
  } catch (e) {
    appendMessage({
      role: 'assistant',
      kind: 'error',
      title: '创建采购需求失败',
      runRef: runId.value,
      content: e?.message || '请检查需求描述后重试'
    })
  } finally {
    busy.value = false
    busyText.value = ''
    scrollToBottom()
  }
}

async function send(preset) {
  const text = (typeof preset === 'string' ? preset : draft.value).trim()
  if (!text || busy.value) return
  draft.value = ''
  const history = collectPlainHistory()

  if (runId.value && flow.value) {
    const st = flow.value.run?.status
    if (st === 'WAITING_HUMAN') {
      await handleDecision(text, null, text)
      return
    }
    if (st === 'WAITING_QUOTES') {
      appendMessage({ role: 'user', kind: 'text', content: text })
      if (/(提前比价|立即比价|结束询价|不等了|开始比价)/.test(text)) {
        if (flow.value.inquiry?.respondedCount) {
          await finishInquiryAction(false)
        } else {
          appendMessage({ role: 'assistant', kind: 'text', content: '现在还没有收到任何报价，至少需要 1 份报价后才能比价。你可以先点询价卡片里的「代录报价」录入一份。' })
        }
      } else {
        const i = flow.value.inquiry
        appendMessage({
          role: 'assistant',
          kind: 'text',
          content: `当前还在等待供应商报价（已收到 ${i?.respondedCount ?? 0}/${i?.totalCount ?? 0} 份）。你可以点询价卡片里的「代录报价」或「用已收报价立即比价」；想开始一个新的采购需求，请点右上角「新对话」。`
        })
      }
      return
    }
    if (st === 'RUNNING') {
      appendMessage({ role: 'user', kind: 'text', content: text })
      appendMessage({ role: 'assistant', kind: 'text', content: 'AI 正在处理当前流程，请稍等片刻再看结果。' })
      return
    }
    // 已完成或失败：识别为新的采购需求才开启新一轮，其余当系统问答
    appendMessage({ role: 'user', kind: 'text', content: text })
    await handleFreeChat(text, history)
    return
  }

  appendMessage({ role: 'user', kind: 'text', content: text })
  await handleFreeChat(text, history)
}

function pushGreeting() {
  messages.value.push({
    id: `m-${Date.now()}-${msgSeq++}`,
    role: 'assistant',
    kind: 'text',
    time: nowTime(),
    content: '你好，我是链枢 AI 助手（系统数据查询由 MCP 工具实时读取）\n你可以直接问我系统里的情况：现在库存还有多少、最近有哪些采购订单、哪家供应商评级最高、某个需求的比价结果如何……我会查询 Java 后端的实时数据后回答。\n也可以直接说你要采购什么，例如：“采购 500 个 M8 螺栓，12 天内送到四川民族学院”，我会帮你完成找供应商、询价、比价、等你拍板后下单的完整流程。'
  })
}

function resetSession() {
  if (busy.value) return
  try {
    sessionStorage.removeItem(STORAGE_KEY)
  } catch (e) {
    /* ignore */
  }
  runId.value = null
  flow.value = null
  messages.value = []
  draft.value = ''
  Object.keys(expandedReports).forEach((k) => delete expandedReports[k])
  pushGreeting()
  scrollToBottom()
}

function goFlow() {
  if (runId.value || flow.value?.run?.id) router.push(`/app/agent/${runId.value || flow.value.run.id}`)
}

function goFlowFor(id) {
  if (id) router.push(`/app/agent/${id}`)
}

async function pollOnce() {
  if (!runId.value || busy.value || deciding.value || finishing.value || savingManual.value) return
  const status = flow.value?.run?.status
  if (!polling.value) return
  try {
    const data = await getAgentFlow(runId.value)
    flow.value = data
    const ns = data.run?.status
    if (data.inquiry && data.inquiry.inquiry) onInquiryReady(data)
    if (ns === 'WAITING_HUMAN' || ns === 'COMPLETED') onReportReady(data)
    if (ns === 'COMPLETED') onOrderReady(data)
    if (['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(ns)) onFlowError(data)
    if (status !== ns) saveSession()
  } catch (e) {
    /* 静默轮询失败，下个周期重试 */
  }
}

async function restoreSession() {
  let saved = null
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    if (raw) saved = JSON.parse(raw)
  } catch (e) {
    saved = null
  }
  if (saved && Array.isArray(saved.messages) && saved.messages.length) {
    messages.value = saved.messages
    // 页面在流式输出中途刷新时，恢复出的旧气泡不应一直显示“生成中”光标
    messages.value.forEach((m) => {
      if (m.streaming) m.streaming = false
    })
    msgSeq = saved.messages.length + 1
    runId.value = saved.runId || null
  }
  if (runId.value) {
    busy.value = true
    busyText.value = '正在恢复当前采购流程…'
    try {
      const data = await getAgentFlow(runId.value)
      flow.value = data
      ensureStageBubbles(data)
      saveSession()
    } catch (e) {
      runId.value = null
      flow.value = null
    } finally {
      busy.value = false
      busyText.value = ''
    }
  }
  if (!messages.value.length) pushGreeting()
  scrollToBottom()
}

onMounted(async () => {
  await restoreSession()
  clockTimer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
  pollTimer = window.setInterval(pollOnce, 3000)
})

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (pollTimer) clearInterval(pollTimer)
  saveSession()
})
</script>

<style scoped>
.agent-chat-page {
  padding-top: 14px;
}

.chat-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 336px;
  gap: 16px;
  align-items: stretch;
}

.chat-main {
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  height: calc(100vh - 136px);
  min-height: 560px;
  overflow: hidden;
  background:
    radial-gradient(ellipse 40% 90% at 0% 0%, color-mix(in srgb, var(--el-color-primary) 8%, transparent), transparent 70%),
    var(--default-box-color);
}

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--art-card-border);
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.agent-avatar {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(135deg, var(--el-color-primary), #2bb673);
  box-shadow: 0 6px 14px color-mix(in srgb, var(--el-color-primary) 28%, transparent);
  flex-shrink: 0;
}

.header-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 17px;
  font-weight: 700;
  color: var(--art-gray-900);
}

.header-sub {
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--art-gray-500);
}

.header-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px 22px 14px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.msg-row {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.msg-row.is-user {
  flex-direction: row-reverse;
}

.msg-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, var(--art-gray-100, #f2f3f5));
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 25%, transparent);
}

.msg-row.is-user .msg-avatar {
  color: #fff;
  background: var(--el-color-primary);
  border-color: transparent;
}

.msg-main {
  max-width: calc(100% - 90px);
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.msg-row.is-user .msg-main {
  align-items: flex-end;
}

.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--art-gray-500);
  margin-bottom: 4px;
  padding: 0 2px;
}

.msg-time {
  font-size: 11.5px;
}

.msg-bubble {
  border-radius: 12px;
  padding: 12px 14px;
  font-size: 13.5px;
  line-height: 1.65;
  color: var(--art-gray-800, #303133);
  background: var(--art-gray-50, #fafafa);
  border: 1px solid var(--art-card-border);
  max-width: 100%;
  overflow: hidden;
}

.msg-bubble.is-user-bubble {
  background: color-mix(in srgb, var(--el-color-primary) 10%, var(--default-box-color));
  border-color: color-mix(in srgb, var(--el-color-primary) 30%, var(--art-card-border));
  color: var(--art-gray-900);
  border-top-right-radius: 4px;
}

.msg-row.is-ai .msg-bubble {
  border-top-left-radius: 4px;
}

.msg-bubble.is-plain {
  max-width: 680px;
}

.pre-wrap {
  white-space: pre-wrap;
  word-break: break-word;
}

.msg-bubble.is-streaming .pre-wrap::after {
  content: '▍';
  margin-left: 1px;
  color: var(--el-color-primary);
  animation: stream-caret 0.9s steps(1) infinite;
}

@keyframes stream-caret {
  50% {
    opacity: 0;
  }
}

.bubble-lead {
  margin-bottom: 10px;
}

.muted {
  color: var(--art-gray-500);
  font-weight: 400;
}

.tip {
  font-size: 12px;
}

.err-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 700;
  color: var(--el-color-danger);
  margin-bottom: 6px;
}

.hist-note {
  margin-top: 6px;
  font-size: 12px;
  color: var(--art-gray-500);
}

.hist-report {
  border: 1px dashed var(--art-card-border);
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 12.5px;
}

.hist-line {
  line-height: 1.7;
}

/* ============ 询价卡片 ============ */
.card-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.card-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--art-gray-900);
}

.inquiry-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
}

.inquiry-summary .stat {
  background: var(--art-gray-100, #f5f6f7);
  border: 1px solid var(--art-card-border);
  border-radius: 8px;
  padding: 8px 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.inquiry-summary .stat span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.inquiry-summary .stat b {
  font-size: 15px;
  color: var(--art-gray-900);
}

.inquiry-summary .stat b.is-ok {
  color: var(--el-color-success);
}

.inquiry-summary .stat b.is-small {
  font-size: 13px;
}

.supplier-list {
  display: flex;
  flex-direction: column;
  border: 1px solid var(--art-card-border);
  border-radius: 8px;
  overflow: hidden;
}

.supplier-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 12px;
  background: var(--default-box-color);
}

.supplier-row + .supplier-row {
  border-top: 1px solid var(--art-card-border);
}

.sup-main {
  flex: 1;
  min-width: 170px;
}

.sup-name {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  font-size: 13.5px;
  color: var(--art-gray-900);
}

.sup-mail {
  margin-top: 2px;
  font-size: 12px;
  color: var(--art-gray-500);
}

.sup-quote {
  width: 190px;
  text-align: right;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.sup-quote b {
  font-size: 14px;
  color: var(--art-gray-900);
}

.sup-quote span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.sup-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.bubble-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.closed-note {
  margin-top: 10px;
  font-size: 12.5px;
  color: var(--art-gray-500);
}

/* ============ 比选报告卡片 ============ */
.rec-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid color-mix(in srgb, var(--el-color-success) 35%, var(--art-card-border));
  background: color-mix(in srgb, var(--el-color-success) 8%, var(--default-box-color));
}

.rec-main {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.rec-rank {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--el-color-success);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}

.rec-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--art-gray-900);
}

.rec-reason {
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--art-gray-500);
}

.rec-nums {
  display: flex;
  gap: 20px;
  flex-shrink: 0;
}

.rec-nums > div {
  display: flex;
  flex-direction: column;
  text-align: right;
}

.rec-nums span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.rec-nums b {
  font-size: 17px;
  color: var(--el-color-success);
}

.rec-nums small {
  font-size: 12px;
  font-weight: 400;
}

.ai-conclusion {
  margin-top: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--art-gray-100, #f5f6f7);
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.ai-conclusion .tag {
  padding: 1px 8px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
  flex-shrink: 0;
}

.rank-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--art-gray-200, #e4e7ed);
  font-weight: 700;
  font-size: 12.5px;
}

.rank-pill.is-first {
  background: var(--el-color-success);
  color: #fff;
}

.amount {
  font-weight: 700;
  color: var(--art-gray-900);
}

.risk-list {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.risk-item {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 8px;
  font-size: 12.5px;
  color: #b26600;
  background: color-mix(in srgb, var(--el-color-warning) 10%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 30%, transparent);
}

.risk-item .el-icon {
  margin-top: 2px;
  flex-shrink: 0;
}

.report-toggle-row {
  margin-top: 8px;
}

.md-body {
  margin-top: 8px;
  padding: 14px 16px;
  border-radius: 8px;
  background: var(--default-box-color);
  border: 1px solid var(--art-card-border);
  font-size: 13px;
  line-height: 1.75;
  overflow-x: auto;
}

.md-body :deep(h1),
.md-body :deep(h2),
.md-body :deep(h3) {
  margin: 12px 0 6px;
  font-size: 14.5px;
  font-weight: 700;
}

.md-body :deep(table) {
  border-collapse: collapse;
  width: 100%;
  margin: 8px 0;
  font-size: 12.5px;
}

.md-body :deep(th),
.md-body :deep(td) {
  border: 1px solid var(--art-card-border);
  padding: 5px 8px;
  text-align: left;
}

.md-body :deep(ul),
.md-body :deep(ol) {
  padding-left: 20px;
  margin: 6px 0;
}

.decision-zone {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--art-card-border);
}

.decision-tip {
  font-size: 13px;
  font-weight: 600;
  color: var(--art-gray-800, #303133);
  margin-bottom: 8px;
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.warn-line {
  margin-top: 8px;
  font-size: 12px;
  color: #b26600;
}

/* ============ 订单卡片 ============ */
.order-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 14px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--el-color-primary) 8%, var(--default-box-color));
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 25%, var(--art-card-border));
}

.order-no {
  font-size: 17px;
  font-weight: 800;
  color: var(--art-gray-900);
}

.order-sub {
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--art-gray-500);
}

.order-amount {
  display: flex;
  flex-direction: column;
  text-align: right;
}

.order-amount span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.order-amount b {
  font-size: 20px;
  color: var(--el-color-primary);
}

.order-amount small {
  font-size: 12px;
  font-weight: 400;
}

.order-grid {
  margin-top: 10px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 14px;
}

.order-grid > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12.5px;
}

.order-grid span {
  color: var(--art-gray-500);
  font-size: 12px;
}

.order-grid b {
  font-weight: 600;
  color: var(--art-gray-900);
  word-break: break-all;
}

.order-grid b.is-ok {
  color: var(--el-color-success);
}

.order-items {
  margin-top: 10px;
  border: 1px solid var(--art-card-border);
  border-radius: 8px;
  overflow: hidden;
}

.order-item-line {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 7px 12px;
  font-size: 12.5px;
  background: var(--default-box-color);
}

.order-item-line + .order-item-line {
  border-top: 1px solid var(--art-card-border);
}

.order-mail-line {
  margin-top: 8px;
  font-size: 12px;
  color: var(--art-gray-500);
  word-break: break-all;
}

/* ============ 输入区 ============ */
.chat-composer {
  flex-shrink: 0;
  padding: 12px 20px 14px;
  border-top: 1px solid var(--art-card-border);
  background: var(--default-box-color);
}

.suggest-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 10px;
  font-size: 12.5px;
}

.suggest-chip {
  border: 1px solid var(--art-card-border);
  background: var(--art-gray-100, #f5f6f7);
  color: var(--art-gray-700, #606266);
  border-radius: 999px;
  padding: 5px 12px;
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.15s;
  font-family: inherit;
}

.suggest-chip:hover:not(:disabled) {
  color: var(--el-color-primary);
  border-color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 8%, transparent);
}

.suggest-chip:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.composer-box {
  display: flex;
  align-items: flex-end;
  gap: 10px;
}

.composer-box :deep(.el-textarea) {
  flex: 1;
}

.composer-box :deep(.el-textarea__inner) {
  border-radius: 10px;
  font-size: 13.5px;
  line-height: 1.6;
  padding: 9px 12px;
}

.send-btn {
  height: 54px;
  padding: 0 20px;
  border-radius: 10px;
  flex-shrink: 0;
}

.composer-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--art-gray-500);
  min-height: 17px;
}

.typing {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--art-gray-500);
  font-size: 13px;
}

.typing .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: bounce 1.1s infinite ease-in-out;
}

.typing .dot:nth-child(2) {
  animation-delay: 0.15s;
}

.typing .dot:nth-child(3) {
  animation-delay: 0.3s;
  margin-right: 4px;
}

@keyframes bounce {
  0%,
  60%,
  100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  30% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

/* ============ 右侧栏 ============ */
.chat-side {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.side-card {
  margin: 0;
  padding: 16px;
}

.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.side-title {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--art-gray-900);
}

.side-demand-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--art-gray-900);
  line-height: 1.4;
}

.side-demand-no {
  margin-top: 2px;
  font-size: 12px;
  color: var(--art-gray-500);
}

.side-items {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.side-item-chip {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  background: var(--art-gray-100, #f5f6f7);
  border: 1px solid var(--art-card-border);
  color: var(--art-gray-700, #606266);
}

.side-steps {
  margin-top: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.side-step {
  display: flex;
  gap: 9px;
  align-items: flex-start;
}

.step-dot {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11.5px;
  font-weight: 700;
  flex-shrink: 0;
  background: var(--art-gray-200, #e4e7ed);
  color: var(--art-gray-500);
  margin-top: 1px;
}

.side-step.done .step-dot {
  background: var(--el-color-success);
  color: #fff;
}

.side-step.active .step-dot {
  background: var(--el-color-primary);
  color: #fff;
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--el-color-primary) 20%, transparent);
}

.side-step.failed .step-dot {
  background: var(--el-color-danger);
  color: #fff;
}

.step-info {
  min-width: 0;
}

.step-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--art-gray-900);
}

.side-step.pending .step-label {
  color: var(--art-gray-500);
  font-weight: 500;
}

.step-sub {
  margin-top: 1px;
  font-size: 12px;
  color: var(--art-gray-500);
  line-height: 1.45;
  word-break: break-word;
}

.side-step.active .step-sub {
  color: var(--el-color-primary);
}

.side-kv {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--art-card-border);
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.kv-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  font-size: 12.5px;
}

.kv-row span {
  color: var(--art-gray-500);
  flex-shrink: 0;
}

.kv-row b {
  font-weight: 600;
  color: var(--art-gray-900);
  text-align: right;
  word-break: break-word;
}

.kv-row b.is-primary {
  color: var(--el-color-primary);
}

.side-actions {
  margin-top: 14px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.guide-card .side-title {
  margin-bottom: 12px;
}

.guide-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.guide-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.g-num {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 12%, transparent);
}

.guide-item b {
  font-size: 13px;
  color: var(--art-gray-900);
}

.guide-item p {
  margin: 2px 0 0;
  font-size: 12px;
  line-height: 1.55;
  color: var(--art-gray-500);
}

@media (max-width: 1180px) {
  .chat-layout {
    grid-template-columns: 1fr;
  }

  .chat-main {
    height: calc(100vh - 136px);
    min-height: 520px;
  }

  .chat-side {
    order: 2;
  }
}
</style>