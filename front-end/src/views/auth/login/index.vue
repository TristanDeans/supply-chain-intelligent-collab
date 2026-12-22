<!-- 登录页面 -->
<template>
  <div class="flex w-full h-screen">
    <LoginLeftView />

    <div class="relative flex-1">
      <AuthTopBar />

      <div class="auth-right-wrap">
        <div class="form">
          <h3 class="title">登录</h3>
          <p class="sub-title">使用系统账号登录链枢管理后台</p>
          <ElForm
            ref="formRef"
            :model="formData"
            :rules="rules"
            @keyup.enter="handleSubmit"
            style="margin-top: 28px"
          >
            <ElFormItem prop="username">
              <ElInput
                class="custom-height"
                placeholder="请输入账号"
                v-model.trim="formData.username"
                autocomplete="username"
                clearable
              />
            </ElFormItem>
            <ElFormItem prop="password">
              <ElInput
                class="custom-height"
                placeholder="请输入密码"
                v-model.trim="formData.password"
                type="password"
                autocomplete="current-password"
                show-password
              />
            </ElFormItem>

            <div style="margin-top: 26px">
              <ElButton
                class="w-full custom-height"
                type="primary"
                size="large"
                :loading="loading"
                @click="handleSubmit"
              >
                {{ loading ? '正在登录…' : '登 录' }}
              </ElButton>
            </div>

            <div class="login-tip">
              <ArtSvgIcon icon="ri:information-line" />
              <span>默认管理员：admin / admin123</span>
            </div>
          </ElForm>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
  import { fetchLogin } from '@/api/auth'
  import { useUserStore } from '@/store/modules/user'
  import type { FormInstance, FormRules } from 'element-plus'

  defineOptions({ name: 'Login' })

  const userStore = useUserStore()
  const router = useRouter()
  const route = useRoute()
  const formRef = ref<FormInstance>()

  const formData = reactive({
    username: '',
    password: ''
  })

  const rules = computed<FormRules>(() => ({
    username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
    password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
  }))

  const loading = ref(false)

  const handleSubmit = async () => {
    if (!formRef.value) return
    const valid = await formRef.value.validate().catch(() => false)
    if (!valid) return

    loading.value = true
    try {
      const { username, password } = formData
      const { token, refreshToken } = await fetchLogin({
        userName: username,
        password
      })
      if (!token) {
        throw new Error('登录失败：未返回令牌')
      }
      userStore.setToken(token, refreshToken)
      userStore.setLoginStatus(true)
      ElMessage.success('登录成功')
      const redirect = route.query.redirect as string
      router.replace(redirect || '/')
    } catch (error) {
      // 错误提示已由链枢请求拦截器统一处理
    } finally {
      loading.value = false
    }
  }
</script>

<style scoped>
  @import './style.css';
</style>

<style scoped>
  .login-tip {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-top: 22px;
    padding-top: 16px;
    border-top: 1px solid var(--art-card-border, var(--art-gray-200));
    color: var(--art-gray-500);
    font-size: 12.5px;
  }
</style>