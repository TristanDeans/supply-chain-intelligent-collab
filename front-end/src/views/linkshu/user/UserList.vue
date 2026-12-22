<template>
  <div class="page">
    <div class="page-card">
      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="用户名/姓名" clearable style="width: 200px" @keyup.enter="search" />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div style="flex: 1"></div>
        <el-button type="primary" :icon="Plus" @click="openCreate">新建用户</el-button>
      </div>

      <el-table :data="rows" border size="small" v-loading="loading">
        <el-table-column prop="username" label="用户名" width="140" />
        <el-table-column prop="realName" label="姓名" width="120" />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column prop="phone" label="电话" width="130" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="160">
          <template #default="{ row }">{{ datetime(row.lastLoginAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">
              {{ row.status === 'ACTIVE' ? '禁用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="resetPassword(row)">重置密码</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新建用户'" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="用户名">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="初始密码" v-if="!form.id">
          <el-input v-model="form.password" placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.realName" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="电话">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple placeholder="选择角色" style="width: 100%">
            <el-option v-for="role in roles" :key="role.id" :label="`${role.name}（${role.code}）`" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" v-if="!form.id">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  changeUserStatus,
  createUser,
  getUserRoles,
  listRoles,
  pageUsers,
  resetUserPassword,
  updateUser
} from '@/api/linkshu/auth'
import { datetime } from '@/utils/format'

const query = reactive({ keyword: '', currentPage: 1, pageSize: 10 })
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const roles = ref([])

const dialogVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: '',
  username: '',
  password: '',
  realName: '',
  email: '',
  phone: '',
  status: 'ACTIVE',
  roleIds: []
})

async function load() {
  loading.value = true
  try {
    const data = await pageUsers(query)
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
  query.currentPage = 1
  load()
}

function openCreate() {
  Object.assign(form, {
    id: '',
    username: '',
    password: '',
    realName: '',
    email: '',
    phone: '',
    status: 'ACTIVE',
    roleIds: []
  })
  dialogVisible.value = true
}

async function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    username: row.username,
    password: '',
    realName: row.realName || '',
    email: row.email || '',
    phone: row.phone || '',
    status: row.status,
    roleIds: []
  })
  try {
    form.roleIds = await getUserRoles(row.id)
  } catch (e) {
    form.roleIds = []
  }
  dialogVisible.value = true
}

async function submit() {
  if (!form.username) {
    ElMessage.warning('请填写用户名')
    return
  }
  if (!form.id && !form.password) {
    ElMessage.warning('请填写初始密码')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await updateUser(form.id, {
        realName: form.realName,
        email: form.email,
        phone: form.phone,
        roleIds: form.roleIds
      })
    } else {
      await createUser({
        username: form.username,
        password: form.password,
        realName: form.realName,
        email: form.email,
        phone: form.phone,
        status: form.status,
        roleIds: form.roleIds
      })
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  const target = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  await ElMessageBox.confirm(`确定${target === 'ACTIVE' ? '启用' : '禁用'}用户 ${row.username}？`, '提示', { type: 'warning' })
  await changeUserStatus(row.id, target)
  ElMessage.success('状态已更新')
  load()
}

async function resetPassword(row) {
  const { value } = await ElMessageBox.prompt(`为 ${row.username} 设置新密码（至少 6 位）：`, '重置密码', {
    inputValidator: (input) => (input && input.length >= 6 ? true : '密码至少 6 位')
  })
  await resetUserPassword(row.id, value)
  ElMessage.success('密码已重置')
}

onMounted(async () => {
  try {
    roles.value = await listRoles()
  } catch (e) {
    roles.value = []
  }
  load()
})
</script>
