<template>
  <div class="page agent-flow-page" v-loading="initialLoading">
    <div v-if="flow" class="flow-wrap">
      <!-- 顶部：需求概览 -->
      <div class="page-card hero-card">
        <div class="hero-top">
          <div class="hero-main">
            <div class="breadcrumb">
              <el-button link type="primary" @click="router.push('/app/agent')">
                <el-icon><ArrowLeft /></el-icon>AI 采购流程
              </el-button>
              <span class="sep">/</span>
              <span>AI 采购工作台</span>
            </div>
            <div class="title-row">
              <h1 class="page-title">{{ demand.title || '采购需求' }}</h1>
              <el-tag :type="dictType(RUN_STATUS, run.status)" effect="dark" round size="large">
                {{ dictLabel(RUN_STATUS, run.status) }}
              </el-tag>
              <span v-if="polling" class="live-tip"><span class="live-dot"></span>实时刷新中</span>
            </div>
            <div class="meta-line">
              <span>需求单号 <b>{{ demand.demandNo || '-' }}</b></span>
              <span>发起时间 <b>{{ datetime(run.startedAt || run.createdAt) }}</b></span>
              <span>收货地址 <b>{{ demand.deliveryAddress || '未填写' }}</b></span>
              <span>期望交期 <b>{{ date(demand.expectedDeliveryDate) }}</b></span>
            </div>
          </div>
          <div class="hero-actions">
            <el-button :icon="Refresh" @click="load()">刷新</el-button>
            <el-button v-if="demand.id" @click="router.push(`/app/demands/${demand.id}`)">需求详情</el-button>
            <el-button v-if="poDraft" type="primary" plain @click="router.push(`/app/orders/${poDraft.id}`)">订单详情</el-button>
          </div>
        </div>

        <div class="demand-strip">
          <div class="strip-label">采购物料</div>
          <div class="chip-row" v-if="demand.items && demand.items.length">
            <div class="item-chip" v-for="item in demand.items" :key="item.id">
              <span class="chip-name">{{ item.materialName }}</span>
              <span class="chip-spec" v-if="item.spec">{{ item.spec }}</span>
              <span class="chip-qty">{{ qty(item.quantity) }} {{ item.unit }}</span>
            </div>
          </div>
          <div class="muted" v-else>AI 正在解析需求明细…</div>
        </div>

        <el-alert
          v-if="run.errorMsg && ['FAILED', 'NEED_MANUAL', 'NO_SUPPLIER'].includes(run.status)"
          type="error"
          :closable="false"
          show-icon
          style="margin-top: 14px"
          :title="run.status === 'NO_SUPPLIER' ? '没有找到合格供应商' : run.status === 'NEED_MANUAL' ? '流程需要人工处理' : 'AI 流程执行失败'"
          :description="run.errorMsg"
        >
          <template #default>
            <div class="err-actions">
              <span>{{ run.errorMsg }}</span>
              <el-button size="small" type="primary" plain @click="router.push(`/app/demands/${demand.id}`)">去调整需求</el-button>
            </div>
          </template>
        </el-alert>
      </div>

      <!-- 流程进度 + 执行明细 -->
      <div class="page-card section-card">
        <div class="card-head">
          <div class="section-title" style="margin: 0">Agent 执行流程</div>
          <span class="muted">共 {{ logs.length }} 条节点记录 · 每 3 秒自动同步</span>
        </div>

        <div class="stepper">
          <div v-for="(stage, index) in stages" :key="stage.key" class="stage" :class="stage.state">
            <div class="stage-dot">
              <el-icon v-if="stage.state === 'done'" :size="17"><Check /></el-icon>
              <el-icon v-else-if="stage.state === 'failed'" :size="17"><Close /></el-icon>
              <span v-else>{{ index + 1 }}</span>
            </div>
            <div class="stage-name">{{ stage.label }}</div>
            <div class="stage-sub">{{ stage.sub }}</div>
          </div>
        </div>

        <el-collapse v-model="logExpanded" class="log-collapse">
          <el-collapse-item name="logs">
            <template #title>
              <span class="log-collapse-title">执行明细</span>
              <span class="muted">展开查看 AI 每一步的输入、输出与耗时</span>
            </template>
            <div class="log-list" v-if="logs.length">
              <div v-for="(log, index) in logs" :key="log.id || index" class="log-item">
                <div class="log-line">
                  <span class="log-index">{{ index + 1 }}</span>
                  <span class="log-name">{{ nodeLabel(log.agentName) }}</span>
                  <el-tag size="small" :type="logTagType(log.status)">{{ statusLabel(log.status) }}</el-tag>
                  <span class="log-dur" v-if="log.durationMs !== null && log.durationMs !== undefined">{{ log.durationMs }} ms</span>
                  <span class="log-time">{{ datetime(log.createdAt) }}</span>
                </div>
                <div class="log-io">
                  <div v-if="log.inputSummary" class="io-line"><span class="io-k">输入</span><span>{{ log.inputSummary }}</span></div>
                  <div v-if="log.outputSummary" class="io-line"><span class="io-k io-k-out">输出</span><span>{{ log.outputSummary }}</span></div>
                  <div v-if="log.errorMsg" class="io-line io-err"><span class="io-k">错误</span><span>{{ log.errorMsg }}</span></div>
                </div>
              </div>
            </div>
            <div v-else class="muted">等待 AI 写入执行记录…</div>
          </el-collapse-item>
        </el-collapse>
      </div>

      <!-- 询价与报价 -->
      <div class="page-card section-card" v-if="inquiry">
        <div class="card-head">
          <div class="section-title" style="margin: 0">
            AI 询价与供应商报价
            <span class="head-extra" v-if="inquiry.inquiry">{{ inquiry.inquiry.inquiryNo }}</span>
          </div>
          <div class="head-right">
            <span v-if="isWaitingQuotes" class="countdown">
              <el-icon><Timer /></el-icon>报价截止倒计时 <b>{{ deadlineText }}</b>
            </span>
            <el-tag :type="dictType(INQUIRY_STATUS, inquiry.inquiry?.status)">
              {{ dictLabel(INQUIRY_STATUS, inquiry.inquiry?.status) }}
            </el-tag>
          </div>
        </div>

        <div class="inquiry-stats">
          <div class="stat-box">
            <span class="stat-label">受邀供应商</span>
            <b class="stat-val">{{ inquiry.totalCount }} <small>家</small></b>
          </div>
          <div class="stat-box">
            <span class="stat-label">已收到报价</span>
            <b class="stat-val is-ok">{{ inquiry.respondedCount }} <small>/ {{ inquiry.totalCount }} 份</small></b>
          </div>
          <div class="stat-box">
            <span class="stat-label">报价截止时间</span>
            <b class="stat-val is-small">{{ datetime(inquiry.inquiry?.deadline) }}</b>
          </div>
          <div class="stat-box">
            <span class="stat-label">已发询价邮件</span>
            <b class="stat-val is-small">{{ inquiry.totalCount }} 封</b>
          </div>
        </div>

        <div class="hint-banner" v-if="isWaitingQuotes">
          <div>
            <b>AI 正在等供应商回价。</b>
            报价全部到齐后会自动比价并生成报告；也可以代录电话/线下报价，或提前结束询价让 AI 立即比价。
          </div>
        </div>

        <div class="inquiry-actions" v-if="isWaitingQuotes">
          <el-button v-if="auth.hasPerm('inquiry:create')" :icon="Plus" @click="openManual()">代录供应商报价</el-button>
          <el-button
            v-if="auth.hasPerm('inquiry:create')"
            type="success"
            :loading="finishing"
            :disabled="!inquiry.respondedCount"
            @click="handleFinishInquiry"
          >
            用已收报价立即比价（{{ inquiry.respondedCount }} 份）
          </el-button>
          <span v-if="!inquiry.respondedCount" class="muted">至少收到 1 份报价后才能提前比价</span>
        </div>

        <el-table :data="inquiry.suppliers || []" border size="small" style="margin-top: 12px">
          <el-table-column type="expand" width="40">
            <template #default="{ row }">
              <div v-if="row.quoteItems && row.quoteItems.length" class="quote-detail">
                <div class="quote-detail-title">{{ row.supplierName }} 报价明细（第 v{{ row.quoteVersion }} 版）</div>
                <div class="quote-item-line" v-for="item in row.quoteItems" :key="item.id">
                  <span class="qi-name">{{ item.materialName }} {{ item.spec }}</span>
                  <span class="qi-calc">{{ qty(item.quantity) }} × {{ money(item.unitPrice) }} 元 = <b>{{ money(item.lineTotal) }} 元</b></span>
                  <span class="muted" v-if="item.deliveryDays">交期 {{ item.deliveryDays }} 天</span>
                  <span class="muted" v-if="item.availableQty">可供 {{ qty(item.availableQty) }}</span>
                </div>
              </div>
              <div v-else class="muted" style="padding: 6px 12px">该供应商尚未提交报价</div>
            </template>
          </el-table-column>
          <el-table-column label="供应商 / 询价邮件收件人" min-width="240">
            <template #default="{ row }">
              <div class="supplier-cell">
                <div class="supplier-name">{{ row.supplierName }}</div>
                <div class="supplier-email">{{ row.supplierEmail || '-' }}</div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="邮件状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="dictType(SEND_STATUS, row.sendStatus)">
                {{ dictLabel(SEND_STATUS, row.sendStatus) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="发送时间" width="150">
            <template #default="{ row }">{{ datetime(row.sentAt) }}</template>
          </el-table-column>
          <el-table-column label="回价状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.respondedAt ? 'success' : 'info'">
                {{ row.respondedAt ? '已报价' : '未报价' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="报价总额" width="120" align="right">
            <template #default="{ row }">
              <span v-if="row.quoteTotal != null" class="amount">{{ money(row.quoteTotal) }} 元</span>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <el-table-column label="供应商报价链接" min-width="210">
            <template #default="{ row }">
              <div v-if="inquiryOpen && row.quoteUrl" class="link-cell">
                <a :href="row.quoteUrl" target="_blank" rel="noopener">{{ row.quoteUrl }}</a>
                <el-button link type="primary" :icon="CopyDocument" @click="copyText(row.quoteUrl)" title="复制链接" />
              </div>
              <span v-else class="muted">{{ inquiryOpen ? '-' : '询价已结束，链接已失效' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="isWaitingQuotes && !row.respondedAt && auth.hasPerm('inquiry:create')"
                link
                type="primary"
                @click="openManual(row.supplierId)"
              >代录报价</el-button>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 比选报告与建议 -->
      <div class="page-card section-card" v-if="showResult">
        <div class="card-head">
          <div class="section-title" style="margin: 0">AI 比选报告与建议</div>
          <el-tag v-if="recommended" type="success" effect="dark" round>AI 推荐 · {{ recommended.supplierName }}</el-tag>
        </div>

        <div class="recommend-banner" v-if="recommended">
          <div class="rec-left">
            <div class="rec-badge">
              <el-icon :size="16"><MagicStick /></el-icon>AI 推荐
            </div>
            <div>
              <div class="rec-name">
                {{ recommended.supplierName }}
                <span class="rank-badge">第 {{ recommended.rank }} 名</span>
              </div>
              <div class="rec-reason">{{ recommended.reason }}</div>
            </div>
          </div>
          <div class="rec-stats">
            <div class="rec-stat">
              <span>综合得分</span>
              <b>{{ money(recommended.score, 1) }}</b>
            </div>
            <div class="rec-stat">
              <span>报价总额</span>
              <b>{{ money(recommended.totalAmount) }} <small>元</small></b>
            </div>
            <div class="rec-stat" v-if="poDraft">
              <span>最终成交</span>
              <b class="is-final">{{ poDraft.supplierName || recommended.supplierName }}</b>
            </div>
          </div>
        </div>

        <div v-if="reportJson.decisionText" class="decision-line">
          <span class="io-k">AI 结论</span>{{ reportJson.decisionText }}
        </div>

        <div class="section-title" style="margin-top: 18px">报价排名</div>
        <el-table :data="ranking" border size="small" :row-class-name="rankingRowClass">
          <el-table-column label="排名" width="80" align="center">
            <template #default="{ row }">
              <span class="rank-pill" :class="{ 'is-first': Number(row.rank) === 1 }">{{ row.rank }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="supplierName" label="供应商" min-width="190" />
          <el-table-column label="综合总分" width="110" align="right">
            <template #default="{ row }"><b>{{ money(row.score, 1) }}</b></template>
          </el-table-column>
          <el-table-column label="报价总额" width="140" align="right">
            <template #default="{ row }"><span class="amount">{{ money(row.totalAmount) }} 元</span></template>
          </el-table-column>
          <el-table-column label="标签" width="170">
            <template #default="{ row }">
              <el-tag v-if="String(row.supplierId) === String(result?.recommendedSupplierId)" type="success" size="small">AI 推荐</el-tag>
              <el-tag v-if="poDraft && String(row.supplierId) === String(poDraft.supplierId)" type="primary" size="small" style="margin-left: 4px">最终成交</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="打分依据" min-width="250" show-overflow-tooltip />
        </el-table>

        <template v-if="riskFlags.length">
          <div class="section-title" style="margin-top: 18px">风险提示</div>
          <div class="risk-list">
            <div class="risk-item" v-for="(risk, index) in riskFlags" :key="index">
              <el-icon><Warning /></el-icon><span>{{ risk }}</span>
            </div>
          </div>
        </template>
        <div v-else class="muted" style="margin-top: 10px">AI 未发现明显风险</div>

        <div class="section-title" style="margin-top: 18px">六维评分明细</div>
        <el-collapse v-model="expandedScores" v-if="scoreGroups.length">
          <el-collapse-item v-for="group in scoreGroups" :key="group.supplierId" :name="group.supplierId">
            <template #title>
              <span class="score-title">
                {{ group.supplierName }}
                <el-tag size="small" :type="group.supplierId === String(result?.recommendedSupplierId) ? 'success' : 'info'">
                  加权总分 {{ money(group.total, 1) }}
                </el-tag>
              </span>
            </template>
            <el-table :data="group.rows" border size="small">
              <el-table-column label="维度" width="110">
                <template #default="{ row }">{{ dimensionText(row.dimension) }}</template>
              </el-table-column>
              <el-table-column label="权重" width="70">
                <template #default="{ row }">{{ row.weight }}%</template>
              </el-table-column>
              <el-table-column label="得分" width="80">
                <template #default="{ row }"><b>{{ row.score }}</b></template>
              </el-table-column>
              <el-table-column prop="reason" label="打分依据" min-width="260" show-overflow-tooltip />
              <el-table-column prop="evidence" label="证据" min-width="160" show-overflow-tooltip />
            </el-table>
          </el-collapse-item>
        </el-collapse>
        <el-empty v-else description="暂无评分明细" :image-size="60" />

        <div class="report-head">
          <div class="section-title" style="margin: 0">AI 比选报告</div>
          <el-button link type="primary" @click="reportExpanded = !reportExpanded">
            {{ reportExpanded ? '收起报告' : '展开完整报告' }}
          </el-button>
        </div>
        <div class="md-body" :class="{ 'is-collapsed': !reportExpanded }" v-html="reportHtml"></div>
      </div>

      <!-- 决策对话 -->
      <div class="page-card section-card decision-card" :class="{ 'is-waiting': isWaitingHuman }" v-if="isWaitingHuman || messages.length">
        <div class="card-head">
          <div class="section-title" style="margin: 0">你的决策</div>
          <el-tag v-if="isWaitingHuman" type="warning" effect="dark" round>等待你告诉 AI 决定</el-tag>
          <el-tag v-else-if="isCompleted" type="success" effect="dark" round>决策已完成</el-tag>
          <el-tag v-else-if="run.status === 'WAITING_QUOTES'" type="info" round>等待报价中</el-tag>
        </div>

        <div v-if="isWaitingHuman" class="decision-guide">
          看完 AI 的比选报告和建议后，直接告诉我你的决定：同意推荐、换一家供应商下单，或者驳回重新询价。
        </div>

        <div class="chat-list" ref="chatList" v-if="messages.length || deciding">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="chat-row"
            :class="msg.role === 'USER' ? 'is-user' : 'is-ai'"
          >
            <div class="chat-avatar">{{ msg.role === 'USER' ? '我' : 'AI' }}</div>
            <div class="chat-bubble">
              <div class="chat-meta">
                <span>{{ msg.role === 'USER' ? (auth.displayName || '我') : 'AI 采购助手' }}</span>
                <span class="chat-time">{{ datetime(msg.createdAt) }}</span>
                <el-tag v-if="msg.role === 'USER' && msg.intent" size="small" type="info" effect="plain">
                  {{ intentLabel(msg.intent) }}
                </el-tag>
              </div>
              <div class="chat-content pre-wrap">{{ msg.content }}</div>
            </div>
          </div>
          <div v-if="deciding" class="chat-row is-ai">
            <div class="chat-avatar">AI</div>
            <div class="chat-bubble thinking">
              <span class="dot"></span><span class="dot"></span><span class="dot"></span>
              AI 正在理解你的决定并执行…
            </div>
          </div>
        </div>

        <div v-if="isWaitingHuman" class="decision-panel">
          <div class="quick-actions">
            <el-button type="primary" size="large" :icon="CircleCheck" :loading="deciding" @click="quickConfirm">
              同意推荐并下单
            </el-button>
            <el-dropdown trigger="click" :disabled="deciding" @command="quickSelect">
              <el-button type="warning" plain size="large" :disabled="deciding">
                选其他供应商下单
                <el-icon class="el-icon--right"><ArrowDown /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-for="row in ranking" :key="row.supplierId" :command="row">
                    第 {{ row.rank }} 名 · {{ row.supplierName }}（{{ money(row.totalAmount) }} 元）
                    <el-tag
                      v-if="String(row.supplierId) === String(result?.recommendedSupplierId)"
                      size="small"
                      type="success"
                      style="margin-left: 6px"
                    >推荐</el-tag>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button type="danger" plain size="large" :loading="deciding" @click="quickReject">
              驳回，重新询价
            </el-button>
          </div>

          <el-alert
            v-if="flow.autoSendAllowed === false"
            type="warning"
            :closable="false"
            show-icon
            style="margin-bottom: 12px"
            title="当前账号没有发送订单权限（po:send）：确认后只生成订单草稿，需由有权限的采购员到订单详情页发送。"
          />

          <div class="input-row">
            <el-input
              v-model="decisionText"
              type="textarea"
              :rows="2"
              resize="none"
              :disabled="deciding"
              placeholder="也可以直接打字告诉 AI，例如：同意推荐并下单 / 选第 2 名下单 / 驳回，换一批供应商重新询价"
              @keydown.ctrl.enter.prevent="sendTextDecision"
            />
            <el-button
              type="primary"
              size="large"
              class="send-btn"
              :loading="deciding"
              :disabled="!decisionText.trim()"
              @click="sendTextDecision"
            >
              <el-icon style="margin-right: 4px"><Promotion /></el-icon>告诉 AI
            </el-button>
          </div>
          <div class="muted input-tip">Ctrl + Enter 快速发送 · 确认下单后 AI 会自动生成采购订单并发送订单邮件</div>
        </div>
        <div v-else-if="run.status === 'WAITING_QUOTES' || run.status === 'RUNNING'" class="muted" style="margin-top: 12px">
          AI 还在询价，比选报告生成后会在这里等你的决定。
        </div>
      </div>

      <!-- 采购订单与邮件 -->
      <div class="page-card section-card order-card" v-if="poDraft">
        <div class="card-head">
          <div class="section-title" style="margin: 0">采购订单与邮件</div>
          <div class="head-right">
            <el-tag :type="dictType(ORDER_STATUS, poDraft.status)" effect="dark" round size="large">
              {{ dictLabel(ORDER_STATUS, poDraft.status) }}
            </el-tag>
            <el-button type="primary" plain @click="router.push(`/app/orders/${poDraft.id}`)">查看订单详情</el-button>
          </div>
        </div>

        <div class="order-banner">
          <div>
            <div class="order-no">{{ poDraft.poNo }}</div>
            <div class="order-sub">
              供应商：<b>{{ poDraft.supplierName || '-' }}</b>
              <span class="dot-sep">·</span>
              订单来源：<b>AI 下单</b>
              <span class="dot-sep">·</span>
              创建时间：<b>{{ datetime(poDraft.createdAt) }}</b>
            </div>
          </div>
          <div class="order-amount">
            <span>订单总额</span>
            <b>{{ money(poDraft.totalAmount) }} <small>{{ poDraft.currency || 'CNY' }}</small></b>
          </div>
        </div>

        <el-descriptions :column="4" border size="small">
          <el-descriptions-item label="供应商">{{ poDraft.supplierName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="供应商邮箱">{{ flow.poSupplierEmail || '-' }}</el-descriptions-item>
          <el-descriptions-item label="付款条件">{{ poDraft.paymentTerms || '-' }}</el-descriptions-item>
          <el-descriptions-item label="期望交期">{{ date(poDraft.expectedDeliveryDate) }}</el-descriptions-item>
          <el-descriptions-item label="发送时间">{{ datetime(poDraft.sentAt) }}</el-descriptions-item>
          <el-descriptions-item label="确认截止">{{ datetime(poDraft.confirmDeadline) }}</el-descriptions-item>
          <el-descriptions-item label="剩余确认时间">
            <span v-if="poDraft.status === 'SENT' || poDraft.status === 'ACCEPTED'" :class="{ 'text-danger': poCountdown === '已超时' }">
              {{ poCountdown }}
            </span>
            <span v-else class="muted">-</span>
          </el-descriptions-item>
          <el-descriptions-item label="收货地址">{{ shipToText }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title" style="margin-top: 18px">订单明细</div>
        <el-table :data="poDraft.items || []" border size="small">
          <el-table-column prop="lineNo" label="#" width="50" />
          <el-table-column prop="materialName" label="物料" min-width="150" />
          <el-table-column prop="spec" label="规格" min-width="120" />
          <el-table-column label="数量" width="100">
            <template #default="{ row }">{{ qty(row.quantity) }} {{ row.unit }}</template>
          </el-table-column>
          <el-table-column label="单价" width="110" align="right">
            <template #default="{ row }">{{ money(row.unitPrice) }} 元</template>
          </el-table-column>
          <el-table-column label="行小计" width="130" align="right">
            <template #default="{ row }"><span class="amount">{{ money(row.lineTotal) }} 元</span></template>
          </el-table-column>
          <el-table-column label="期望到货" width="120">
            <template #default="{ row }">{{ date(row.expectedDate) }}</template>
          </el-table-column>
        </el-table>

        <template v-if="poMails.length">
          <div class="section-title" style="margin-top: 18px">订单邮件</div>
          <el-table :data="poMails" border size="small">
            <el-table-column label="类型" width="110">
              <template #default="{ row }">{{ mailTypeLabel(row.bizType) }}</template>
            </el-table-column>
            <el-table-column prop="subject" label="邮件主题" min-width="300" show-overflow-tooltip />
            <el-table-column prop="recipient" label="收件人" min-width="200" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="dictType(NOTIFY_STATUS, row.status)">{{ dictLabel(NOTIFY_STATUS, row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="发送时间" width="150">
              <template #default="{ row }">{{ datetime(row.sentAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPreview(row)">预览正文</el-button>
              </template>
            </el-table-column>
          </el-table>
        </template>
        <el-alert
          v-else-if="isCompleted"
          type="info"
          :closable="false"
          show-icon
          style="margin-top: 16px"
          title="订单邮件尚未发送：订单草稿已生成，请由有 po:send 权限的采购员在订单详情页发送。"
        />
      </div>
    </div>

    <div v-else-if="!initialLoading" class="page-card empty-card">
      <el-empty description="没有找到这次 AI 采购流程">
        <el-button type="primary" @click="router.push('/app/agent')">返回 AI 采购流程</el-button>
      </el-empty>
    </div>

    <!-- 代录报价 -->
    <el-dialog v-model="manualVisible" title="代录供应商报价（电话 / 微信 / 线下）" width="840px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="供应商">
          <el-select v-model="manual.supplierId" placeholder="选择受邀供应商" style="width: 320px">
            <el-option
              v-for="s in inquiry?.suppliers || []"
              :key="s.supplierId"
              :label="s.supplierName"
              :value="s.supplierId"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <el-table :data="manual.items" border size="small">
        <el-table-column prop="materialName" label="物料" min-width="130" />
        <el-table-column prop="spec" label="规格" width="110" />
        <el-table-column label="数量" width="90">
          <template #default="{ row }">{{ qty(row.quantity) }}</template>
        </el-table-column>
        <el-table-column label="含税单价" width="140">
          <template #default="{ row }"><el-input v-model="row.unitPrice" placeholder="必填" /></template>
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
        <el-button type="primary" :loading="savingManual" @click="submitManual">提交报价</el-button>
      </template>
    </el-dialog>

    <!-- 邮件正文预览 -->
    <el-dialog v-model="previewVisible" title="邮件正文预览" width="780px" destroy-on-close>
      <div class="mail-meta">
        <span>{{ previewSubject }}</span>
      </div>
      <iframe class="mail-frame" :srcdoc="previewHtml" sandbox="allow-popups allow-popups-to-escape-sandbox"></iframe>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { marked } from 'marked'
import {
  ArrowDown,
  ArrowLeft,
  Check,
  CircleCheck,
  Close,
  CopyDocument,
  MagicStick,
  Plus,
  Promotion,
  Refresh,
  Timer,
  Warning
} from '@element-plus/icons-vue'
import { decideAgent, finishInquiryEarly, getAgentFlow } from '@/api/linkshu/agent'
import { manualQuote, previewNotification } from '@/api/linkshu/inquiry'
import { useAuthStore } from '@/stores/auth'
import {
  INQUIRY_STATUS,
  NOTIFY_STATUS,
  ORDER_STATUS,
  RUN_STATUS,
  SEND_STATUS,
  dictLabel,
  dictType
} from '@/utils/dict'
import { countdown, date, datetime, money, parseJson, qty } from '@/utils/format'

marked.setOptions({ gfm: true, breaks: true })

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const runId = computed(() => route.params.runId)
const flow = ref(null)
const initialLoading = ref(false)
const now = ref(Date.now())
const logExpanded = ref(['logs'])
const reportExpanded = ref(true)
const expandedScores = ref([])
const decisionText = ref('')
const deciding = ref(false)
const finishing = ref(false)
const pollFailing = ref(false)

const chatList = ref(null)
let lastMessageCount = -1

const manualVisible = ref(false)
const savingManual = ref(false)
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

const previewVisible = ref(false)
const previewHtml = ref('')
const previewSubject = ref('')

const DIMENSIONS = {
  price: '价格',
  qualification: '资质',
  delivery: '交期',
  quality: '质量',
  history: '历史履约',
  risk: '风险'
}

const NODE_LABELS = {
  parse_demand: '解析需求',
  retrieve_candidates: '检索候选供应商',
  verify_qualifications: '资质校验',
  create_inquiry: '创建询价并发邮件',
  compare_quotes: '比价与生成报告',
  manual_confirm: '人工决策确认',
  finalize: '生成订单草稿',
  send_order: '发送订单邮件'
}

const NODE_STATUS = {
  SUCCESS: { text: '成功', type: 'success' },
  FAILED: { text: '失败', type: 'danger' },
  SKIPPED: { text: '跳过', type: 'info' },
  RUNNING: { text: '执行中', type: 'warning' }
}

const INTENT_LABELS = {
  CONFIRM: '同意推荐',
  SELECT: '指定供应商',
  REJECT: '驳回重询',
  UNCLEAR: '未理解',
  INFO: 'AI 建议'
}

const run = computed(() => flow.value?.run || {})
const demand = computed(() => flow.value?.demand || {})
const inquiry = computed(() => flow.value?.inquiry || null)
const result = computed(() => flow.value?.result || null)
const logs = computed(() => flow.value?.logs || [])
const scores = computed(() => flow.value?.scores || [])
const messages = computed(() => flow.value?.messages || [])
const poDraft = computed(() => flow.value?.poDraft || null)
const notifications = computed(() => flow.value?.notifications || [])
const poMails = computed(() => notifications.value.filter((n) => String(n.bizType || '').startsWith('PO_')))

const isWaitingQuotes = computed(() => run.value.status === 'WAITING_QUOTES')
const inquiryOpen = computed(() => {
  const q = inquiry.value?.inquiry
  if (!q) return false
  return !q.closedAt && !['TIMEOUT', 'CANCELLED', 'EVALUATED', 'APPROVED'].includes(q.status)
})
const isWaitingHuman = computed(() => run.value.status === 'WAITING_HUMAN')
const isCompleted = computed(() => run.value.status === 'COMPLETED')
const polling = computed(() => ['RUNNING', 'WAITING_QUOTES'].includes(run.value.status))

const ranking = computed(() => {
  const data = parseJson(result.value?.ranking, [])
  return Array.isArray(data) ? data : []
})

const hasResult = computed(() => Boolean(result.value && (result.value.reportMd || ranking.value.length)))
// 驳回重询后旧的一轮报告还在库里，等新报价期间不展示，避免把上一轮结论当成当前建议
const showResult = computed(
  () => hasResult.value && !['RUNNING', 'WAITING_QUOTES'].includes(run.value.status)
)

const recommended = computed(() => {
  if (!ranking.value.length) return null
  const hit = ranking.value.find((row) => String(row.supplierId) === String(result.value?.recommendedSupplierId))
  return hit || ranking.value[0]
})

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

const scoreGroups = computed(() => {
  const map = new Map()
  scores.value.forEach((score) => {
    const key = String(score.supplierId)
    if (!map.has(key)) {
      map.set(key, { supplierId: key, supplierName: score.supplierName || `供应商 ${key}`, rows: [], total: 0 })
    }
    const group = map.get(key)
    group.rows.push(score)
    group.total += (Number(score.score || 0) * Number(score.weight || 0)) / 100
  })
  return Array.from(map.values()).sort((a, b) => b.total - a.total)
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

const deadlineText = computed(() => {
  now.value
  return countdown(inquiry.value?.inquiry?.deadline) || '-'
})

const poCountdown = computed(() => {
  now.value
  return countdown(poDraft.value?.confirmDeadline) || '-'
})

const shipToText = computed(() => {
  const data = parseJson(poDraft.value?.shipTo, null)
  const fallbackAddr = demand.value.deliveryAddress || '-'
  if (!data) return fallbackAddr
  if (typeof data === 'string') return data
  return data.address || data.deliveryAddress || fallbackAddr
})

const anyRunning = computed(() => Boolean(flow.value) && polling.value)

const stages = computed(() => {
  const status = run.value.status
  const names = logs.value.map((l) => l.agentName)
  const latest = (name) => {
    for (let i = logs.value.length - 1; i >= 0; i -= 1) {
      if (logs.value[i].agentName === name) return logs.value[i]
    }
    return null
  }
  const hasLog = (name) => names.includes(name)
  const logState = (name) => {
    const log = latest(name)
    if (!log) return null
    if (log.status === 'FAILED') return 'failed'
    if (log.status === 'SUCCESS' || log.status === 'SKIPPED') return 'done'
    return 'active'
  }
  const failed = ['FAILED', 'NO_SUPPLIER', 'NEED_MANUAL'].includes(status)

  const result2 = []

  // 1 解析需求
  result2.push({
    key: 'parse',
    label: '解析需求',
    sub: hasLog('parse_demand') ? '提取物料、规格与数量' : '提取物料、规格与数量',
    state: logState('parse_demand') || (status === 'RUNNING' ? 'active' : 'pending')
  })

  // 2 检索候选
  result2.push({
    key: 'retrieve',
    label: '检索候选供应商',
    sub: hasLog('retrieve_candidates') ? '按品类与物料匹配' : '按品类与物料匹配',
    state: logState('retrieve_candidates') || (hasLog('parse_demand') && status === 'RUNNING' ? 'active' : 'pending')
  })

  // 3 资质校验
  result2.push({
    key: 'verify',
    label: '资质校验',
    sub: hasLog('verify_qualifications') ? '核对资质与品类覆盖' : '核对资质与品类覆盖',
    state: logState('verify_qualifications') || (hasLog('retrieve_candidates') && status === 'RUNNING' ? 'active' : 'pending')
  })

  // 4 发询价
  const inquiryCount = inquiry.value?.totalCount
  result2.push({
    key: 'inquiry',
    label: '发送询价邮件',
    sub: inquiryCount ? `已邀 ${inquiryCount} 家 · 已发询价邮件` : '向合格供应商发询价邮件',
    state:
      status === 'NO_SUPPLIER'
        ? 'failed'
        : logState('create_inquiry') || (hasLog('verify_qualifications') && status === 'RUNNING' ? 'active' : 'pending')
  })

  // 5 等待报价
  let quoteState = 'pending'
  if (isWaitingQuotes.value) quoteState = 'active'
  else if (isWaitingHuman.value || isCompleted.value || hasLog('compare_quotes')) quoteState = 'done'
  else if (failed && hasLog('create_inquiry')) quoteState = 'pending'
  result2.push({
    key: 'quotes',
    label: '等待供应商报价',
    sub: inquiry.value
      ? `${inquiry.value.respondedCount || 0} / ${inquiry.value.totalCount || 0} 家已回价`
      : '等待供应商回价',
    state: quoteState
  })

  // 6 比价报告
  let compareState = logState('compare_quotes')
  if (!compareState) {
    if (isWaitingHuman.value || isCompleted.value) compareState = 'done'
    else compareState = 'pending'
  }
  if (status === 'NEED_MANUAL' && !hasLog('compare_quotes')) compareState = 'failed'
  result2.push({
    key: 'compare',
    label: '比价并生成报告',
    sub: isWaitingQuotes.value || status === 'RUNNING'
      ? '六维评分 · 生成报告'
      : recommended.value
        ? `推荐 ${recommended.value.supplierName}`
        : '六维评分 · 生成报告',
    state: compareState
  })

  // 7 人工确认
  let confirmState = 'pending'
  if (isWaitingHuman.value) confirmState = 'active'
  else if (isCompleted.value) confirmState = 'done'
  else if (isWaitingQuotes.value) confirmState = 'pending'
  else if (hasLog('manual_confirm')) confirmState = logState('manual_confirm')
  result2.push({
    key: 'confirm',
    label: '你的决策确认',
    sub: isWaitingHuman.value
      ? '等你拍板'
      : isCompleted.value
        ? poDraft.value
          ? `${poDraft.value.supplierName || '供应商'} 成交`
          : '已确认'
        : isWaitingQuotes.value && hasLog('manual_confirm')
          ? '已驳回，重新询价中'
          : '人工确认 / 指定 / 驳回',
    state: confirmState
  })

  // 8 生成订单
  let finalizeState = 'pending'
  if (logState('finalize')) finalizeState = logState('finalize')
  else if (poDraft.value) finalizeState = 'done'
  else if (isCompleted.value) finalizeState = 'pending'
  result2.push({
    key: 'finalize',
    label: '生成采购订单',
    sub: poDraft.value ? poDraft.value.poNo || '订单草稿已生成' : '按成交供应商生成订单',
    state: finalizeState
  })

  // 9 发订单邮件
  let sendState = logState('send_order') || 'pending'
  if (!logState('send_order') && poDraft.value && ['SENT', 'ACCEPTED', 'SHIPPED', 'RECEIVED'].includes(poDraft.value.status)) {
    sendState = 'done'
  }
  if (!logState('send_order') && poDraft.value && ['DRAFT', 'PENDING_APPROVAL'].includes(poDraft.value.status)) {
    sendState = 'pending'
  }
  const sendLog = latest('send_order')
  result2.push({
    key: 'send',
    label: '发送订单邮件',
    sub: sendLog
      ? sendLog.status === 'SUCCESS'
        ? '订单邮件已发给供应商'
        : sendLog.status === 'FAILED'
          ? '发送失败，可在订单页重发'
          : '未发送（订单草稿待处理）'
      : poDraft.value && ['SENT', 'ACCEPTED'].includes(poDraft.value.status)
        ? '订单邮件已发给供应商'
        : '发给成交供应商确认',
    state: sendState
  })

  return result2
})

function nodeLabel(name) {
  return NODE_LABELS[name] || name || 'AI 节点'
}

function statusLabel(status) {
  return (NODE_STATUS[status] || { text: status || '-' }).text
}

function logTagType(status) {
  return (NODE_STATUS[status] || { type: 'info' }).type
}

function intentLabel(intent) {
  return INTENT_LABELS[intent] || intent
}

function dimensionText(dimension) {
  return DIMENSIONS[dimension] || dimension
}

function mailTypeLabel(bizType) {
  const map = {
    PO_SEND: '订单邮件',
    PO_REMIND: '催办提醒',
    PO_CLOSE: '关闭通知',
    INQUIRY_SEND: '询价邮件'
  }
  return map[bizType] || bizType
}

function rankingRowClass({ row }) {
  const classes = []
  if (String(row.supplierId) === String(result.value?.recommendedSupplierId)) classes.push('row-recommended')
  if (poDraft.value && String(row.supplierId) === String(poDraft.value.supplierId)) classes.push('row-final')
  return classes.join(' ')
}

async function scrollChatToBottom() {
  await nextTick()
  if (chatList.value) chatList.value.scrollTop = chatList.value.scrollHeight
}

async function load(silent = false) {
  if (!silent) initialLoading.value = true
  try {
    const data = await getAgentFlow(runId.value)
    flow.value = data
    pollFailing.value = false
    const count = (data?.messages || []).length
    if (count !== lastMessageCount) {
      lastMessageCount = count
      scrollChatToBottom()
    }
    if (!expandedScores.value.length && scoreGroups.value.length) {
      expandedScores.value = [scoreGroups.value[0].supplierId]
    }
  } catch (e) {
    if (silent) pollFailing.value = true
    if (!flow.value && !silent) flow.value = null
  } finally {
    initialLoading.value = false
  }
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
    navigator.clipboard
      .writeText(text)
      .then(() => ElMessage.success('报价链接已复制'))
      .catch(fallback)
  } else {
    fallback()
  }
}

function openManual(supplierId) {
  if (!inquiry.value) return
  manual.supplierId = supplierId || ''
  manual.deliveryDays = 30
  manual.paymentTerms = '月结 30 天'
  manual.taxIncluded = true
  manual.freightIncluded = false
  manual.freightAmount = ''
  manual.moq = ''
  manual.remark = ''
  manual.items = (inquiry.value.items || []).map((item) => ({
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
    ElMessage.warning('请为每行物料填写含税单价')
    return
  }
  savingManual.value = true
  try {
    await manualQuote(inquiry.value.inquiry.id, {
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
    ElMessage.success('报价已代录，AI 已收到这份报价')
    await load(true)
    // 报价齐全时后端会自动推进到比价，轮询几次等待最新状态
    if (run.value.status === 'WAITING_QUOTES' && inquiry.value?.respondedCount >= inquiry.value?.totalCount) {
      for (let i = 0; i < 8 && run.value.status === 'WAITING_QUOTES'; i += 1) {
        await new Promise((resolve) => setTimeout(resolve, 1200))
        await load(true)
      }
      if (isWaitingHuman.value) ElMessage.success('所有报价已到齐，AI 已完成比价并生成报告')
    }
  } finally {
    savingManual.value = false
  }
}

async function handleFinishInquiry() {
  if (!inquiry.value?.respondedCount) {
    ElMessage.warning('还没有收到任何报价，至少需要 1 份报价才能比价')
    return
  }
  try {
    await ElMessageBox.confirm(
      `将提前结束本轮询价：未报价供应商的报价链接会立即失效，AI 马上用已收到的 ${inquiry.value.respondedCount} 份报价进行比价并生成报告。`,
      '提前比价',
      { type: 'warning', confirmButtonText: '立即比价', cancelButtonText: '再等等' }
    )
  } catch (e) {
    return
  }
  finishing.value = true
  try {
    await finishInquiryEarly(runId.value)
    await load(true)
    for (let i = 0; i < 12 && run.value.status === 'WAITING_QUOTES'; i += 1) {
      await new Promise((resolve) => setTimeout(resolve, 1200))
      await load(true)
    }
    if (isWaitingHuman.value) ElMessage.success('AI 已完成比价并生成报告，等待你的决定')
    else if (run.value.status === 'NEED_MANUAL' || run.value.status === 'FAILED') ElMessage.error('AI 比价未能完成，请查看流程日志')
  } finally {
    finishing.value = false
  }
}

async function submitDecision(text, hint) {
  const content = (text || '').trim()
  if (!content || deciding.value) return
  deciding.value = true
  try {
    const res = await decideAgent(runId.value, hint ? { text: content, hint } : { text: content })
    if (res.intent !== 'UNCLEAR') decisionText.value = ''
    await load(true)
    if (res.intent === 'UNCLEAR') {
      ElMessage.warning(res.reply || 'AI 没太理解你的决定，请换个说法')
    } else if (res.intent === 'REJECT') {
      ElMessage.success('已驳回，AI 正在重新找供应商并发起新一轮询价')
    } else if (res.sent) {
      ElMessage.success(`订单 ${res.poNo || ''} 已生成，AI 已发送订单邮件`)
    } else if (res.poId) {
      ElMessage.success(`订单 ${res.poNo || ''} 已生成（草稿待发送）`)
    } else {
      ElMessage.success(res.reply || '已确认')
    }
  } finally {
    deciding.value = false
  }
}

function quickConfirm() {
  submitDecision('同意推荐并下单', 'CONFIRM')
}

function quickSelect(row) {
  if (!row) return
  submitDecision(`选择【${row.supplierName}】下单`, 'SELECT')
}

async function quickReject() {
  let reason = ''
  try {
    const res = await ElMessageBox.prompt('填写驳回原因（可留空，默认重新询价）', '驳回并重新询价', {
      confirmButtonText: '驳回并重新询价',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：价格偏高，重新找供应商'
    })
    reason = res.value || ''
  } catch (e) {
    return
  }
  await submitDecision(reason ? `驳回，${reason}` : '驳回，重新询价', 'REJECT')
}

function sendTextDecision() {
  if (!decisionText.value.trim()) return
  submitDecision(decisionText.value, null)
}

async function openPreview(row) {
  try {
    const html = await previewNotification(row.id)
    previewHtml.value = typeof html === 'string' ? html : String(html || '')
    previewSubject.value = row.subject || ''
    previewVisible.value = true
  } catch (e) {
    ElMessage.warning('正文已过期或不存在')
  }
}

let clockTimer = null
let pollTimer = null

function onTimerTick() {
  now.value = Date.now()
}

onMounted(async () => {
  await load()
  clockTimer = window.setInterval(onTimerTick, 1000)
  pollTimer = window.setInterval(() => {
    if (anyRunning.value && !deciding.value && !finishing.value && !savingManual.value && !initialLoading.value && !pollFailing.value) {
      load(true)
    }
  }, 3000)
})

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
  if (pollTimer) clearInterval(pollTimer)
})

watch(
  () => route.params.runId,
  (val) => {
    if (val && flow.value && String(val) !== String(flow.value.run?.id)) {
      flow.value = null
      expandedScores.value = []
      lastMessageCount = -1
      load()
    }
  }
)
</script>

<style scoped>
.agent-flow-page {
  padding-top: 14px;
}

.flow-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-card {
  margin: 0;
}

/* ============ 顶部概览 ============ */
.hero-card {
  padding: 20px 22px;
  background:
    radial-gradient(ellipse 45% 130% at 0% 0%, color-mix(in srgb, var(--el-color-primary) 12%, transparent), transparent 70%),
    var(--default-box-color);
}

.hero-top {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  align-items: flex-start;
}

.hero-main {
  min-width: 300px;
  flex: 1;
}

.breadcrumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--art-gray-500);
  margin-bottom: 8px;
}

.breadcrumb .sep {
  color: var(--art-gray-400, var(--art-gray-500));
}

.title-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.title-row .page-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  line-height: 1.25;
}

.live-tip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--el-color-primary);
  font-weight: 500;
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: pulse 1.2s infinite;
}

@keyframes pulse {
  0% { box-shadow: 0 0 0 0 color-mix(in srgb, var(--el-color-primary) 55%, transparent); }
  100% { box-shadow: 0 0 0 7px transparent; }
}

.meta-line {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 22px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--art-gray-500);
}

.meta-line b {
  color: var(--art-gray-700);
  font-weight: 600;
}

.hero-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.demand-strip {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--art-card-border);
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.strip-label {
  font-size: 12.5px;
  color: var(--art-gray-500);
  padding-top: 5px;
  flex-shrink: 0;
}

.chip-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.item-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border-radius: 8px;
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  font-size: 13px;
}

.chip-name {
  font-weight: 600;
  color: var(--art-gray-900);
}

.chip-spec {
  color: var(--art-gray-500);
}

.chip-qty {
  color: var(--el-color-primary);
  font-weight: 600;
}

.err-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 4px;
}

/* ============ 通用卡片头 ============ */
.section-card {
  padding: 20px 22px;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.card-head .section-title {
  margin: 0;
}

.head-extra {
  font-size: 13px;
  font-weight: 500;
  color: var(--art-gray-500);
  margin-left: 8px;
}

.head-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

/* ============ 流程步骤条 ============ */
.stepper {
  display: flex;
  overflow-x: auto;
  padding: 10px 2px 6px;
  margin-bottom: 12px;
}

.stage {
  position: relative;
  flex: 1 0 124px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 0 4px;
}

.stage:not(:last-child)::after {
  content: '';
  position: absolute;
  top: 15px;
  left: calc(50% + 20px);
  right: calc(-50% + 20px);
  height: 2px;
  background: var(--art-card-border);
  border-radius: 2px;
}

.stage.done:not(:last-child)::after {
  background: color-mix(in srgb, var(--el-color-success) 60%, transparent);
}

.stage.failed:not(:last-child)::after {
  background: color-mix(in srgb, var(--el-color-danger) 50%, transparent);
}

.stage-dot {
  position: relative;
  z-index: 1;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 13px;
  background: var(--default-box-color);
  border: 2px solid var(--art-card-border);
  color: var(--art-gray-500);
  transition: all 0.2s ease;
}

.stage.done .stage-dot {
  background: var(--el-color-success);
  border-color: var(--el-color-success);
  color: #fff;
}

.stage.active .stage-dot {
  background: var(--el-color-primary);
  border-color: var(--el-color-primary);
  color: #fff;
  box-shadow: 0 0 0 5px color-mix(in srgb, var(--el-color-primary) 18%, transparent);
  animation: breathe 1.8s ease-in-out infinite;
}

.stage.failed .stage-dot {
  background: var(--el-color-danger);
  border-color: var(--el-color-danger);
  color: #fff;
}

@keyframes breathe {
  0%, 100% { box-shadow: 0 0 0 3px color-mix(in srgb, var(--el-color-primary) 22%, transparent); }
  50% { box-shadow: 0 0 0 8px color-mix(in srgb, var(--el-color-primary) 8%, transparent); }
}

.stage-name {
  margin-top: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--art-gray-900);
  line-height: 1.4;
}

.stage.pending .stage-name {
  color: var(--art-gray-500);
  font-weight: 500;
}

.stage-sub {
  margin-top: 3px;
  font-size: 11.5px;
  line-height: 1.45;
  color: var(--art-gray-500);
  min-height: 32px;
  word-break: break-all;
}

/* ============ 执行日志 ============ */
.log-collapse {
  border: none;
}

.log-collapse :deep(.el-collapse-item__header) {
  height: 40px;
  border-bottom: none;
  background: transparent;
  gap: 10px;
}

.log-collapse :deep(.el-collapse-item__wrap) {
  border-bottom: none;
  background: transparent;
}

.log-collapse :deep(.el-collapse-item__content) {
  padding-bottom: 0;
}

.log-collapse-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--art-gray-900);
  margin-right: 4px;
}

.log-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 4px;
}

.log-item {
  border: 1px solid var(--art-card-border);
  border-radius: 10px;
  padding: 10px 14px;
  background: var(--art-gray-100);
}

.log-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.log-index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--default-box-color);
  border: 1px solid var(--art-card-border);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 600;
  color: var(--art-gray-500);
  flex-shrink: 0;
}

.log-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--art-gray-900);
}

.log-dur {
  font-size: 12px;
  color: var(--art-gray-500);
  font-variant-numeric: tabular-nums;
}

.log-time {
  margin-left: auto;
  font-size: 12px;
  color: var(--art-gray-500);
}

.log-io {
  margin-top: 8px;
  padding-left: 32px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.io-line {
  display: flex;
  gap: 8px;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--art-gray-700);
  white-space: pre-wrap;
  word-break: break-all;
}

.io-k {
  flex-shrink: 0;
  height: 20px;
  line-height: 20px;
  padding: 0 7px;
  border-radius: 5px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary) 10%, transparent);
}

.io-k-out {
  color: var(--el-color-success);
  background: color-mix(in srgb, var(--el-color-success) 12%, transparent);
}

.io-err {
  color: var(--el-color-danger);
}

/* ============ 询价 ============ */
.countdown {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  color: var(--el-color-warning-dark-2, var(--el-color-warning));
  font-weight: 500;
}

.countdown b {
  font-variant-numeric: tabular-nums;
}

.inquiry-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.stat-box {
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid var(--art-card-border);
  background: var(--art-gray-100);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.stat-label {
  font-size: 12.5px;
  color: var(--art-gray-500);
}

.stat-val {
  font-size: 24px;
  font-weight: 700;
  color: var(--art-gray-900);
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}

.stat-val small {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--art-gray-500);
}

.stat-val.is-ok {
  color: var(--el-color-success);
}

.stat-val.is-small {
  font-size: 15px;
  line-height: 1.5;
}

.hint-banner {
  padding: 11px 14px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--el-color-primary) 8%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-primary) 22%, transparent);
  color: var(--art-gray-700);
  font-size: 13px;
  line-height: 1.65;
}

.hint-banner b {
  color: var(--el-color-primary);
  margin-right: 4px;
}

.inquiry-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.supplier-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.supplier-name {
  font-weight: 600;
  color: var(--art-gray-900);
}

.supplier-email {
  font-size: 12px;
  color: var(--art-gray-500);
  word-break: break-all;
}

.link-cell {
  display: flex;
  align-items: center;
  gap: 6px;
}

.link-cell a {
  color: var(--el-color-primary);
  text-decoration: none;
  font-size: 12.5px;
  word-break: break-all;
  line-height: 1.4;
}

.link-cell a:hover {
  text-decoration: underline;
}

.quote-detail {
  padding: 10px 16px;
  background: var(--art-gray-100);
  border-radius: 8px;
  margin: 4px 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.quote-detail-title {
  font-weight: 600;
  font-size: 13px;
  color: var(--art-gray-900);
}

.quote-item-line {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 13px;
  color: var(--art-gray-700);
}

.qi-name {
  font-weight: 600;
  color: var(--art-gray-900);
}

/* ============ 比选报告 ============ */
.recommend-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  padding: 18px 20px;
  border-radius: 14px;
  background:
    linear-gradient(135deg, color-mix(in srgb, var(--el-color-success) 12%, var(--default-box-color)), var(--default-box-color));
  border: 1px solid color-mix(in srgb, var(--el-color-success) 35%, var(--art-card-border));
}

.rec-left {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 280px;
  flex: 1;
}

.rec-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 7px 12px;
  border-radius: 10px;
  background: var(--el-color-success);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
  box-shadow: 0 6px 14px color-mix(in srgb, var(--el-color-success) 30%, transparent);
}

.rec-name {
  font-size: 19px;
  font-weight: 700;
  color: var(--art-gray-900);
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.rank-badge {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-color-success);
  background: color-mix(in srgb, var(--el-color-success) 14%, transparent);
  padding: 2px 9px;
  border-radius: 999px;
}

.rec-reason {
  margin-top: 5px;
  font-size: 13px;
  color: var(--art-gray-600);
  line-height: 1.55;
}

.rec-stats {
  display: flex;
  gap: 24px;
  flex-wrap: wrap;
}

.rec-stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.rec-stat span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.rec-stat b {
  font-size: 20px;
  font-weight: 700;
  color: var(--art-gray-900);
  font-variant-numeric: tabular-nums;
  line-height: 1.3;
}

.rec-stat b small {
  font-size: 12px;
  font-weight: 500;
  color: var(--art-gray-500);
}

.rec-stat b.is-final {
  font-size: 15px;
  color: var(--el-color-primary);
}

.decision-line {
  margin-top: 14px;
  padding: 10px 14px;
  border-radius: 10px;
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--art-gray-700);
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.rank-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 26px;
  height: 26px;
  padding: 0 6px;
  border-radius: 8px;
  background: var(--art-gray-100);
  color: var(--art-gray-700);
  font-weight: 700;
  font-size: 13px;
}

.rank-pill.is-first {
  background: var(--el-color-success);
  color: #fff;
}

:deep(.row-recommended) td {
  background: color-mix(in srgb, var(--el-color-success) 6%, transparent) !important;
}

:deep(.row-final) td:first-child {
  box-shadow: inset 3px 0 0 var(--el-color-primary);
}

.risk-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.risk-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 9px 12px;
  border-radius: 9px;
  background: color-mix(in srgb, var(--el-color-warning) 9%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 30%, transparent);
  font-size: 13px;
  line-height: 1.6;
  color: var(--art-gray-800, var(--art-gray-900));
}

.risk-item .el-icon {
  color: var(--el-color-warning);
  margin-top: 3px;
  flex-shrink: 0;
}

.score-title {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
  font-size: 14px;
  color: var(--art-gray-900);
}

.report-head {
  margin-top: 18px;
  margin-bottom: 10px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.md-body {
  border: 1px solid var(--art-card-border);
  border-radius: 12px;
  padding: 18px 22px;
  background: var(--art-gray-100);
  max-height: 520px;
  overflow-y: auto;
  font-size: 14px;
  line-height: 1.8;
  color: var(--art-gray-800, var(--art-gray-900));
}

.md-body.is-collapsed {
  max-height: 230px;
  overflow: hidden;
  position: relative;
}

.md-body.is-collapsed::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 70px;
  background: linear-gradient(to bottom, transparent, var(--art-gray-100));
  pointer-events: none;
}

.md-body :deep(h1),
.md-body :deep(h2),
.md-body :deep(h3),
.md-body :deep(h4) {
  margin: 16px 0 8px;
  color: var(--art-gray-900);
  font-weight: 700;
  line-height: 1.4;
}

.md-body :deep(h1) { font-size: 18px; }
.md-body :deep(h2) { font-size: 16px; }
.md-body :deep(h3) { font-size: 14.5px; }
.md-body :deep(h1:first-child),
.md-body :deep(h2:first-child),
.md-body :deep(h3:first-child) { margin-top: 0; }

.md-body :deep(p) {
  margin: 8px 0;
}

.md-body :deep(ul),
.md-body :deep(ol) {
  margin: 8px 0;
  padding-left: 22px;
}

.md-body :deep(li) {
  margin: 4px 0;
}

.md-body :deep(strong) {
  color: var(--art-gray-900);
  font-weight: 700;
}

.md-body :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 10px 0;
  font-size: 13px;
}

.md-body :deep(th),
.md-body :deep(td) {
  border: 1px solid var(--art-card-border);
  padding: 6px 10px;
  text-align: left;
}

.md-body :deep(th) {
  background: var(--default-box-color);
  font-weight: 600;
}

.md-body :deep(blockquote) {
  margin: 8px 0;
  padding: 6px 12px;
  border-left: 3px solid var(--el-color-primary);
  background: var(--default-box-color);
  color: var(--art-gray-600);
}

.md-body :deep(code) {
  padding: 1px 5px;
  border-radius: 4px;
  background: var(--default-box-color);
  font-size: 12.5px;
}

/* ============ 决策对话 ============ */
.decision-card.is-waiting {
  border-color: color-mix(in srgb, var(--el-color-warning) 55%, var(--art-card-border));
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--el-color-warning) 10%, transparent);
}

.decision-guide {
  padding: 10px 14px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--el-color-warning) 10%, transparent);
  border: 1px solid color-mix(in srgb, var(--el-color-warning) 28%, transparent);
  font-size: 13.5px;
  color: var(--art-gray-700);
  line-height: 1.65;
  margin-bottom: 14px;
}

.chat-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 460px;
  overflow-y: auto;
  padding: 4px 4px 10px;
  margin-bottom: 14px;
}

.chat-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  max-width: 88%;
}

.chat-row.is-user {
  align-self: flex-end;
  flex-direction: row-reverse;
}

.chat-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
  background: linear-gradient(135deg, var(--el-color-primary), var(--el-color-success));
  box-shadow: 0 4px 10px color-mix(in srgb, var(--el-color-primary) 25%, transparent);
}

.chat-row.is-user .chat-avatar {
  background: var(--el-color-primary);
  box-shadow: none;
}

.chat-bubble {
  padding: 10px 14px;
  border-radius: 4px 14px 14px 14px;
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
}

.chat-row.is-user .chat-bubble {
  border-radius: 14px 4px 14px 14px;
  background: color-mix(in srgb, var(--el-color-primary) 12%, var(--default-box-color));
  border-color: color-mix(in srgb, var(--el-color-primary) 28%, var(--art-card-border));
}

.chat-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 5px;
  font-size: 12px;
  color: var(--art-gray-500);
}

.chat-row.is-user .chat-meta {
  justify-content: flex-end;
}

.chat-time {
  font-size: 11.5px;
  color: var(--art-gray-500);
}

.chat-content {
  font-size: 14px;
  line-height: 1.75;
  color: var(--art-gray-900);
}

.chat-bubble.thinking {
  display: flex;
  align-items: center;
  gap: 4px;
  color: var(--art-gray-500);
  font-size: 13px;
}

.dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: blink 1.2s infinite ease-in-out;
}

.dot:nth-child(2) { animation-delay: 0.2s; }
.dot:nth-child(3) { animation-delay: 0.4s; }

@keyframes blink {
  0%, 80%, 100% { opacity: 0.25; transform: scale(0.8); }
  40% { opacity: 1; transform: scale(1); }
}

.decision-panel {
  border-top: 1px dashed var(--art-card-border);
  padding-top: 14px;
}

.quick-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.input-row {
  display: flex;
  align-items: stretch;
  gap: 10px;
}

.input-row :deep(.el-textarea__inner) {
  font-size: 14px;
  line-height: 1.6;
}

.send-btn {
  height: auto;
  min-width: 108px;
}

.input-tip {
  margin-top: 6px;
}

/* ============ 订单 ============ */
.order-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  padding: 16px 20px;
  border-radius: 12px;
  background: var(--art-gray-100);
  border: 1px solid var(--art-card-border);
  margin-bottom: 14px;
}

.order-no {
  font-size: 20px;
  font-weight: 700;
  color: var(--art-gray-900);
  letter-spacing: 0.3px;
}

.order-sub {
  margin-top: 6px;
  font-size: 13px;
  color: var(--art-gray-500);
}

.order-sub b {
  color: var(--art-gray-700);
}

.dot-sep {
  margin: 0 6px;
  color: var(--art-gray-400, var(--art-gray-500));
}

.order-amount {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}

.order-amount span {
  font-size: 12px;
  color: var(--art-gray-500);
}

.order-amount b {
  font-size: 26px;
  font-weight: 700;
  color: var(--el-color-danger);
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
}

.order-amount b small {
  font-size: 12px;
  color: var(--art-gray-500);
  font-weight: 500;
}

.text-danger {
  color: var(--el-color-danger);
  font-weight: 600;
}

/* ============ 弹窗 ============ */
.mail-meta {
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--art-gray-600);
  font-weight: 600;
}

.mail-frame {
  width: 100%;
  height: 520px;
  border: 1px solid var(--art-card-border);
  border-radius: 8px;
  background: #fff;
}

.empty-card {
  padding: 40px 20px;
}

@media (max-width: 1100px) {
  .inquiry-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .input-row {
    flex-direction: column;
  }

  .send-btn {
    height: 40px;
  }
}
</style>