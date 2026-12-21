<template>
  <AuthShell>
    <div class="head">
      <span class="eyebrow">Get started</span>
      <h2 class="head__title">创建账号</h2>
      <p class="head__desc">注册后即可创建个人空间、上传图片并体验 AI 能力</p>
    </div>

    <a-form
      :model="formState"
      name="register"
      autocomplete="off"
      layout="vertical"
      class="form"
      @finish="handleSubmit"
    >
      <a-form-item
        name="userAccount"
        :rules="[
          { required: true, message: '请输入账号' },
          { min: 4, message: '账号长度不能小于 4 位' },
        ]"
      >
        <a-input v-model:value="formState.userAccount" size="large" placeholder="账号（≥ 4 位）">
          <template #prefix><UserOutlined /></template>
        </a-input>
      </a-form-item>
      <a-form-item
        name="userPassword"
        :rules="[
          { required: true, message: '请输入密码' },
          { min: 8, message: '密码长度不能小于 8 位' },
        ]"
      >
        <a-input-password
          v-model:value="formState.userPassword"
          size="large"
          placeholder="密码（≥ 8 位）"
        >
          <template #prefix><LockOutlined /></template>
        </a-input-password>
      </a-form-item>
      <a-form-item
        name="checkPassword"
        :rules="[
          { required: true, message: '请再次输入密码' },
          { min: 8, message: '确认密码长度不能小于 8 位' },
        ]"
      >
        <a-input-password
          v-model:value="formState.checkPassword"
          size="large"
          placeholder="确认密码"
        >
          <template #prefix><SafetyOutlined /></template>
        </a-input-password>
      </a-form-item>

      <a-button type="primary" html-type="submit" size="large" block :loading="loading" class="submit">
        注册并开始使用
      </a-button>
    </a-form>

    <div class="switch">
      已有账号？
      <router-link to="/user/login">直接登录</router-link>
    </div>

    <div class="hint">
      <CheckCircleOutlined />
      注册成功后会自动创建默认的个人空间，随后即可上传图片。
    </div>
  </AuthShell>
</template>
<script lang="ts" setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  CheckCircleOutlined,
  LockOutlined,
  SafetyOutlined,
  UserOutlined,
} from '@ant-design/icons-vue'
import AuthShell from '@/components/auth/AuthShell.vue'
import { userRegisterUsingPost } from '@/api/userController.ts'

const router = useRouter()
const loading = ref(false)

const formState = reactive<API.UserRegisterRequest>({
  userAccount: '',
  userPassword: '',
  checkPassword: '',
})

const handleSubmit = async (values: any) => {
  if (values.userPassword !== values.checkPassword) {
    message.error('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    const res = await userRegisterUsingPost(values)
    if (res.data.code === 0 && res.data.data) {
      message.success('注册成功，请登录')
      router.replace('/user/login')
    } else {
      message.error('注册失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('注册失败：' + (e?.message ?? '网络异常'))
  }
  loading.value = false
}
</script>

<style scoped>
.head {
  margin-bottom: 22px;
}

.head__title {
  margin-top: 12px;
  font-size: 26px;
  font-weight: 750;
  letter-spacing: -0.035em;
  color: var(--ink-1);
}

.head__desc {
  margin-top: 6px;
  font-size: 13px;
  color: var(--ink-3);
}

.form :deep(.ant-input-affix-wrapper) {
  padding-block: 10px;
}

.submit {
  margin-top: 6px;
  height: 48px !important;
  border-radius: var(--r-s);
  font-size: 15px;
}

.switch {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: var(--ink-3);
}

.switch a {
  font-weight: 700;
  margin-left: 4px;
}

.hint {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin-top: 18px;
  padding: 10px 12px;
  border: 1px dashed var(--color-hairline);
  border-radius: var(--r-m);
  background: var(--color-surface-soft);
  color: var(--color-mute);
  font-size: 11.5px;
  line-height: 1.65;
}

.hint :deep(svg) {
  flex: none;
  margin-top: 2px;
  color: var(--color-primary);
}
</style>
