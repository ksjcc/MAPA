<template>
  <AuthShell>
    <div class="head">
      <span class="eyebrow">Welcome back</span>
      <h2 class="head__title">登录云图库</h2>
      <p class="head__desc">继续管理你的图片、空间与团队素材</p>
    </div>

    <a-form
      :model="formState"
      name="login"
      autocomplete="off"
      layout="vertical"
      class="form"
      @finish="handleSubmit"
    >
      <a-form-item name="userAccount" :rules="[{ required: true, message: '请输入账号' }]">
        <a-input v-model:value="formState.userAccount" size="large" placeholder="请输入账号">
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
          placeholder="请输入密码"
        >
          <template #prefix><LockOutlined /></template>
        </a-input-password>
      </a-form-item>

      <a-button type="primary" html-type="submit" size="large" block :loading="loading" class="submit">
        登录
      </a-button>
    </a-form>

    <div class="switch">
      还没有账号？
      <router-link to="/user/register">免费注册</router-link>
    </div>

    <div class="hint">
      <InfoCircleOutlined />
      账号 ≥ 4 位，密码 ≥ 8 位；管理员账号登录后可进入后台管理。
    </div>
  </AuthShell>
</template>
<script lang="ts" setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { InfoCircleOutlined, LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import AuthShell from '@/components/auth/AuthShell.vue'
import { userLoginUsingPost } from '@/api/userController.ts'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const router = useRouter()
const route = useRoute()
const loginUserStore = useLoginUserStore()
const loading = ref(false)

const formState = reactive<API.UserLoginRequest>({
  userAccount: '',
  userPassword: '',
})

const handleSubmit = async () => {
  loading.value = true
  try {
    const res = await userLoginUsingPost(formState)
    if (res.data.code === 0 && res.data.data) {
      await loginUserStore.fetchLoginUser()
      message.success('登录成功')
      const redirect = route.query.redirect as string | undefined
      if (redirect && /^https?:\/\//.test(redirect)) {
        window.location.href = redirect
        return
      }
      router.replace(redirect || '/my_space')
    } else {
      message.error('登录失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('登录失败：' + (e?.message ?? '网络异常'))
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
