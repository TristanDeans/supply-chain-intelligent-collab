<!-- 用户头像与账号菜单 -->
<template>
  <ElPopover
    ref="userMenuPopover"
    placement="bottom-end"
    :width="264"
    :hide-after="0"
    :offset="10"
    trigger="click"
    :show-arrow="false"
    popper-class="user-menu-popover"
    popper-style="padding: 0;"
  >
    <template #reference>
      <button
        type="button"
        class="user-avatar-trigger"
        :title="`${displayName} · 个人中心`"
        aria-label="打开账号菜单"
      >
        <span>{{ avatarInitial }}</span>
      </button>
    </template>

    <template #default>
      <div class="user-menu">
        <div class="user-summary">
          <div class="user-avatar user-avatar-lg">{{ avatarInitial }}</div>
          <div class="user-summary-text">
            <div class="user-name">{{ displayName }}</div>
            <div class="user-handle">@{{ username || 'user' }}</div>
          </div>
        </div>

        <div v-if="roleLabels.length" class="role-row">
          <span v-for="role in roleLabels" :key="role" class="role-chip">{{ role }}</span>
        </div>

        <div class="menu-divider"></div>

        <button type="button" class="menu-item" @click="goProfile">
          <ArtSvgIcon icon="ri:user-3-line" class="menu-icon" />
          <span class="menu-label">个人中心</span>
          <ArtSvgIcon icon="ri:arrow-right-s-line" class="menu-arrow" />
        </button>

        <button type="button" class="menu-item" @click="toGithub">
          <ArtSvgIcon icon="ri:github-line" class="menu-icon" />
          <span class="menu-label">GitHub 仓库</span>
          <ArtSvgIcon icon="ri:arrow-right-up-line" class="menu-arrow" />
        </button>

        <div class="menu-divider"></div>

        <button type="button" class="logout-btn" @click="loginOut">退出登录</button>
      </div>
    </template>
  </ElPopover>
</template>

<script setup lang="ts">
  import { ElMessageBox } from 'element-plus'
  import { useRouter } from 'vue-router'
  import { useAuthStore } from '@/stores/auth'
  import { useUserStore } from '@/store/modules/user'
  import { WEB_LINKS } from '@/utils/constants'

  defineOptions({ name: 'ArtUserMenu' })

  const router = useRouter()
  const authStore = useAuthStore()
  const userStore = useUserStore()
  const userMenuPopover = ref()

  const { user } = storeToRefs(authStore)
  const displayName = computed(() => user.value?.realName || user.value?.username || '平台用户')
  const username = computed(() => user.value?.username || '')
  const avatarInitial = computed(() => (username.value || displayName.value).trim().slice(0, 1).toUpperCase() || 'U')

  const ROLE_LABELS: Record<string, string> = {
    ADMIN: '管理员',
    PROCUREMENT_MANAGER: '采购经理',
    BUYER: '采购员',
    APPROVER: '审批人',
    WAREHOUSE: '仓管员'
  }
  const roleLabels = computed(() =>
    (user.value?.roles || []).map((role: string) => ROLE_LABELS[role] || role)
  )

  const closeUserMenu = (): void => {
    userMenuPopover.value?.hide()
  }

  const goProfile = (): void => {
    closeUserMenu()
    router.push('/app/profile')
  }

  const toGithub = (): void => {
    closeUserMenu()
    window.open(WEB_LINKS.GITHUB, '_blank', 'noopener,noreferrer')
  }

  const loginOut = (): void => {
    closeUserMenu()
    ElMessageBox.confirm('退出后需要重新登录才能继续使用链枢平台。', '退出登录', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning',
      customClass: 'login-out-dialog'
    })
      .then(() => {
        userStore.logOut()
      })
      .catch(() => {})
  }
</script>

<style scoped>
  .user-avatar-trigger {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    padding: 0;
    border: 2px solid rgba(255, 255, 255, 0.85);
    border-radius: 50%;
    outline: none;
    color: #fff;
    font-size: 15px;
    font-weight: 600;
    line-height: 1;
    letter-spacing: 0;
    cursor: pointer;
    background: linear-gradient(135deg, #178b63 0%, #21b77d 55%, #4bd69c 100%);
    box-shadow: 0 2px 8px rgba(23, 139, 99, 0.28);
    transition: transform 0.18s ease, box-shadow 0.18s ease;
  }

  .user-avatar-trigger:hover,
  .user-avatar-trigger:focus-visible {
    transform: translateY(-1px);
    box-shadow: 0 5px 14px rgba(23, 139, 99, 0.36), 0 0 0 3px rgba(33, 183, 125, 0.14);
  }

  .user-menu {
    padding: 18px 16px 14px;
  }

  .user-summary {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .user-avatar {
    display: inline-flex;
    flex-shrink: 0;
    align-items: center;
    justify-content: center;
    width: 42px;
    height: 42px;
    border-radius: 50%;
    color: #fff;
    font-weight: 600;
    line-height: 1;
    background: linear-gradient(135deg, #178b63 0%, #21b77d 55%, #4bd69c 100%);
  }

  .user-avatar-lg {
    width: 46px;
    height: 46px;
    font-size: 18px;
    box-shadow: 0 4px 12px rgba(23, 139, 99, 0.24);
  }

  .user-summary-text {
    min-width: 0;
    flex: 1;
  }

  .user-name {
    overflow: hidden;
    color: var(--art-gray-900, #1f2937);
    font-size: 14px;
    font-weight: 600;
    line-height: 20px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .user-handle {
    margin-top: 2px;
    overflow: hidden;
    color: var(--art-gray-500, #8a94a6);
    font-size: 12px;
    line-height: 18px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .role-row {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 12px;
  }

  .role-chip {
    padding: 2px 9px;
    border-radius: 999px;
    color: #16805c;
    font-size: 12px;
    line-height: 20px;
    background: rgba(33, 183, 125, 0.1);
  }

  .menu-divider {
    height: 1px;
    margin: 14px 0 8px;
    background: var(--art-border-color, rgba(148, 163, 184, 0.22));
  }

  .menu-item {
    display: flex;
    align-items: center;
    width: 100%;
    padding: 9px 10px;
    border: 0;
    border-radius: 8px;
    color: var(--art-gray-800, #334155);
    font-size: 13.5px;
    line-height: 20px;
    text-align: left;
    cursor: pointer;
    background: transparent;
    transition: background-color 0.16s ease, color 0.16s ease;
  }

  .menu-item:hover,
  .menu-item:focus-visible {
    outline: none;
    color: var(--el-color-primary, #21b77d);
    background: rgba(33, 183, 125, 0.08);
  }

  .menu-icon {
    margin-right: 10px;
    font-size: 17px;
  }

  .menu-label {
    flex: 1;
  }

  .menu-arrow {
    color: var(--art-gray-400, #94a3b8);
    font-size: 16px;
  }

  .logout-btn {
    width: 100%;
    padding: 8px 10px;
    border: 1px solid rgba(239, 68, 68, 0.22);
    border-radius: 8px;
    color: #dc4c4c;
    font-size: 13px;
    line-height: 20px;
    cursor: pointer;
    background: rgba(239, 68, 68, 0.035);
    transition: background-color 0.16s ease, border-color 0.16s ease;
  }

  .logout-btn:hover,
  .logout-btn:focus-visible {
    outline: none;
    border-color: rgba(239, 68, 68, 0.4);
    background: rgba(239, 68, 68, 0.08);
  }
</style>
