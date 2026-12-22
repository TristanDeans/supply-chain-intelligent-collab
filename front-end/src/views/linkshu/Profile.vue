<template>
  <div class="profile-page">
    <section class="profile-hero">
      <div class="hero-person">
        <div class="profile-avatar">{{ avatarInitial }}</div>
        <div class="hero-copy">
          <div class="hero-eyebrow"><span class="status-dot"></span>当前登录账号</div>
          <h2>{{ displayName }}</h2>
          <p>@{{ username || 'user' }} · {{ roleText || '链枢平台用户' }}</p>
        </div>
      </div>
      <div class="hero-badge">
        <ArtSvgIcon icon="ri:shield-check-line" />
        <span>已授权 {{ permissionCount }} 项功能权限</span>
      </div>
    </section>

    <div class="profile-grid">
      <section class="page-card info-card">
        <div class="card-heading">
          <span class="heading-icon"><ArtSvgIcon icon="ri:user-3-line" /></span>
          <div>
            <h3>账号信息</h3>
            <p>当前登录身份与角色授权</p>
          </div>
        </div>

        <div class="info-list">
          <div class="info-row">
            <span class="info-label">姓名</span>
            <span class="info-value">{{ realName || '未设置' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">登录账号</span>
            <span class="info-value mono">{{ username || '-' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">账号角色</span>
            <span class="info-value">
              <template v-if="roleLabels.length">
                <span v-for="role in roleLabels" :key="role" class="role-tag">{{ role }}</span>
              </template>
              <template v-else>普通用户</template>
            </span>
          </div>
          <div class="info-row">
            <span class="info-label">功能权限</span>
            <span class="info-value">{{ permissionCount }} 项已授权</span>
          </div>
        </div>

        <div class="info-note">
          <ArtSvgIcon icon="ri:information-line" />
          <span>账号由平台管理员统一管理，角色决定可查看和操作的业务范围。</span>
        </div>
      </section>

      <section class="page-card repo-card">
        <div class="repo-top">
          <div class="repo-mark"><ArtSvgIcon icon="ri:github-line" /></div>
          <div class="repo-title">
            <div class="repo-owner">TristanDeans /</div>
            <h3>supply-chain-intelligent-collab</h3>
          </div>
        </div>

        <p class="repo-desc">
          链枢 · 制造业供应链智能协同平台。覆盖采购需求、供应商管理、智能询价、六维报价评估、订单协同与到货验收，采用 Spring Boot + FastAPI 双服务架构。
        </p>

        <div class="tech-tags">
          <span>Spring Boot</span>
          <span>FastAPI</span>
          <span>LangGraph</span>
          <span>Vue 3</span>
        </div>

        <div class="repo-footer">
          <span class="repo-url">github.com/TristanDeans/supply-chain-intelligent-collab</span>
          <a class="repo-link" :href="githubUrl" target="_blank" rel="noopener noreferrer">
            <ArtSvgIcon icon="ri:github-line" />
            <span>访问 GitHub 仓库</span>
            <ArtSvgIcon icon="ri:arrow-right-up-line" />
          </a>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
  import { useAuthStore } from '@/stores/auth'
  import { WEB_LINKS } from '@/utils/constants'

  defineOptions({ name: 'UserProfile' })

  const auth = useAuthStore()
  const githubUrl = WEB_LINKS.GITHUB
  const ROLE_LABELS = {
    ADMIN: '管理员',
    PROCUREMENT_MANAGER: '采购经理',
    BUYER: '采购员',
    APPROVER: '审批人',
    WAREHOUSE: '仓管员'
  }

  const user = computed(() => auth.user || {})
  const realName = computed(() => user.value.realName || '')
  const username = computed(() => user.value.username || '')
  const displayName = computed(() => realName.value || username.value || '平台用户')
  const avatarInitial = computed(
    () => (username.value || displayName.value).trim().slice(0, 1).toUpperCase() || 'U'
  )
  const roleLabels = computed(() => (user.value.roles || []).map((role) => ROLE_LABELS[role] || role))
  const roleText = computed(() => roleLabels.value.join(' / '))
  const permissionCount = computed(() => (user.value.permissions || []).length)

  onMounted(async () => {
    try {
      await auth.loadMe()
    } catch (e) {
      // 离线预览时继续展示本地已登录的会话信息
    }
  })
</script>

<style scoped>
  .profile-page {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }

  .profile-hero {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 18px;
    flex-wrap: wrap;
    padding: 24px 26px;
    overflow: hidden;
    border: 1px solid var(--art-card-border, rgba(148, 163, 184, 0.2));
    border-radius: 16px;
    background:
      radial-gradient(ellipse 55% 150% at 100% 0%, rgba(33, 183, 125, 0.2), transparent 70%),
      radial-gradient(ellipse 38% 120% at 0% 110%, rgba(23, 139, 99, 0.1), transparent 72%),
      var(--default-box-color, #fff);
  }

  .hero-person {
    display: flex;
    align-items: center;
    gap: 18px;
    min-width: 0;
  }

  .profile-avatar {
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    width: 72px;
    height: 72px;
    border: 3px solid rgba(255, 255, 255, 0.86);
    border-radius: 22px;
    color: #fff;
    font-size: 30px;
    font-weight: 650;
    letter-spacing: 0;
    background: linear-gradient(135deg, #178b63 0%, #21b77d 55%, #4bd69c 100%);
    box-shadow: 0 10px 24px rgba(23, 139, 99, 0.25);
  }

  .hero-copy {
    min-width: 0;
  }

  .hero-eyebrow {
    display: flex;
    align-items: center;
    gap: 6px;
    color: var(--art-gray-500, #7b8799);
    font-size: 12.5px;
    line-height: 18px;
  }

  .status-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: #21b77d;
    box-shadow: 0 0 0 3px rgba(33, 183, 125, 0.14);
  }

  .hero-copy h2 {
    margin: 4px 0 4px;
    color: var(--art-gray-900, #1f2937);
    font-size: 24px;
    font-weight: 650;
    line-height: 32px;
  }

  .hero-copy p {
    margin: 0;
    color: var(--art-gray-600, #667085);
    font-size: 13.5px;
    line-height: 22px;
  }

  .hero-badge {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    padding: 8px 12px;
    border: 1px solid rgba(33, 183, 125, 0.18);
    border-radius: 999px;
    color: #178b63;
    font-size: 12.5px;
    font-weight: 500;
    line-height: 18px;
    background: rgba(33, 183, 125, 0.08);
  }

  .hero-badge .art-svg-icon {
    font-size: 16px;
  }

  .profile-grid {
    display: grid;
    grid-template-columns: minmax(0, 0.92fr) minmax(0, 1.08fr);
    gap: 16px;
    align-items: stretch;
  }

  .page-card {
    padding: 22px 24px;
    border: 1px solid var(--art-card-border, rgba(148, 163, 184, 0.2));
    border-radius: 16px;
    background: var(--default-box-color, #fff);
  }

  .card-heading {
    display: flex;
    align-items: center;
    gap: 11px;
    margin-bottom: 18px;
  }

  .heading-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 38px;
    height: 38px;
    border-radius: 11px;
    color: var(--el-color-primary, #21b77d);
    font-size: 20px;
    background: rgba(33, 183, 125, 0.1);
  }

  .card-heading h3,
  .repo-title h3 {
    margin: 0;
    color: var(--art-gray-900, #1f2937);
    font-weight: 600;
  }

  .card-heading h3 {
    font-size: 16px;
    line-height: 23px;
  }

  .card-heading p {
    margin: 2px 0 0;
    color: var(--art-gray-500, #8792a2);
    font-size: 12.5px;
    line-height: 18px;
  }

  .info-list {
    display: flex;
    flex-direction: column;
  }

  .info-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
    min-height: 48px;
    padding: 8px 0;
    border-bottom: 1px dashed var(--art-card-border, rgba(148, 163, 184, 0.22));
  }

  .info-row:last-child {
    border-bottom: 0;
  }

  .info-label {
    flex-shrink: 0;
    color: var(--art-gray-600, #667085);
    font-size: 13.5px;
  }

  .info-value {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-wrap: wrap;
    gap: 6px;
    color: var(--art-gray-900, #1f2937);
    font-size: 13.5px;
    font-weight: 500;
    text-align: right;
  }

  .info-value.mono {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    letter-spacing: 0.01em;
  }

  .role-tag {
    padding: 2px 9px;
    border-radius: 999px;
    color: #16805c;
    font-size: 12px;
    line-height: 20px;
    background: rgba(33, 183, 125, 0.1);
  }

  .info-note {
    display: flex;
    align-items: flex-start;
    gap: 7px;
    margin-top: 16px;
    padding: 10px 12px;
    border-radius: 10px;
    color: var(--art-gray-600, #667085);
    font-size: 12.5px;
    line-height: 20px;
    background: rgba(148, 163, 184, 0.08);
  }

  .info-note .art-svg-icon {
    flex-shrink: 0;
    margin-top: 2px;
    color: var(--el-color-primary, #21b77d);
    font-size: 15px;
  }

  .repo-card {
    display: flex;
    flex-direction: column;
    position: relative;
    overflow: hidden;
  }

  .repo-card::after {
    content: '';
    position: absolute;
    right: -60px;
    top: -70px;
    width: 190px;
    height: 190px;
    border-radius: 50%;
    pointer-events: none;
    background: radial-gradient(circle, rgba(33, 183, 125, 0.1) 0%, transparent 68%);
  }

  .repo-top {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .repo-mark {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    width: 46px;
    height: 46px;
    border-radius: 14px;
    color: #fff;
    font-size: 25px;
    background: linear-gradient(145deg, #24292f 0%, #424d5c 100%);
    box-shadow: 0 6px 16px rgba(36, 41, 47, 0.2);
  }

  .repo-owner {
    margin-bottom: 1px;
    color: var(--art-gray-500, #8792a2);
    font-size: 12.5px;
    line-height: 18px;
  }

  .repo-title h3 {
    font-size: 17px;
    line-height: 25px;
    overflow-wrap: anywhere;
  }

  .repo-desc {
    margin: 18px 0 14px;
    color: var(--art-gray-600, #667085);
    font-size: 13.5px;
    line-height: 24px;
  }

  .tech-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .tech-tags span {
    padding: 3px 10px;
    border: 1px solid var(--art-card-border, rgba(148, 163, 184, 0.22));
    border-radius: 7px;
    color: var(--art-gray-700, #475467);
    font-size: 12px;
    line-height: 20px;
    background: rgba(148, 163, 184, 0.06);
  }

  .repo-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
    flex-wrap: wrap;
    margin-top: auto;
    padding-top: 20px;
  }

  .repo-url {
    min-width: 0;
    color: var(--art-gray-500, #8792a2);
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 11.5px;
    line-height: 18px;
    overflow-wrap: anywhere;
  }

  .repo-link {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    flex-shrink: 0;
    padding: 8px 14px;
    border-radius: 9px;
    color: #fff;
    font-size: 13px;
    font-weight: 500;
    line-height: 20px;
    text-decoration: none;
    background: linear-gradient(135deg, #178b63 0%, #21b77d 100%);
    box-shadow: 0 4px 12px rgba(23, 139, 99, 0.2);
    transition: transform 0.18s ease, box-shadow 0.18s ease;
  }

  .repo-link:hover,
  .repo-link:focus-visible {
    outline: none;
    color: #fff;
    transform: translateY(-1px);
    box-shadow: 0 7px 18px rgba(23, 139, 99, 0.28);
  }

  .repo-link .art-svg-icon {
    font-size: 16px;
  }

  @media (max-width: 1024px) {
    .profile-grid {
      grid-template-columns: 1fr;
    }
  }

  @media (max-width: 640px) {
    .profile-hero {
      padding: 20px;
    }

    .profile-avatar {
      width: 60px;
      height: 60px;
      border-radius: 18px;
      font-size: 25px;
    }

    .hero-copy h2 {
      font-size: 21px;
    }

    .page-card {
      padding: 18px;
    }
  }
</style>
