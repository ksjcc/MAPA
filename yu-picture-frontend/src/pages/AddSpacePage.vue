<template>
  <div id="addSpacePage" class="page page--narrow">
    <PageHeader
      eyebrow="空间管理"
      :title="`${isEdit ? '编辑' : '创建'}${SPACE_TYPE_MAP[spaceType]}`"
      :subtitle="
        spaceType === SPACE_TYPE_ENUM.TEAM
          ? '团队空间支持成员协作：可以邀请成员、分配角色，并共享同一份图库。'
          : '个人空间用于存放你自己的图片，容量与数量按空间等级配额。'
      "
    >
      <template #actions>
        <a-button @click="router.back()">
          <template #icon><ArrowLeftOutlined /></template>
          返回
        </a-button>
      </template>
    </PageHeader>

    <div class="space-layout">
      <!-- 表单 -->
      <section class="form-card panel">
        <div class="section-title">基础信息</div>
        <a-form
          name="spaceForm"
          layout="vertical"
          :model="spaceForm"
          class="space-form"
          @finish="handleSubmit"
        >
          <a-form-item
            name="spaceName"
            label="空间名称"
            :rules="[{ required: true, message: '请输入空间名称' }]"
          >
            <a-input
              v-model:value="spaceForm.spaceName"
              size="large"
              placeholder="例如：品牌视觉素材库"
              allow-clear
            />
          </a-form-item>

          <a-form-item v-if="!isEdit" name="spaceLevel" label="空间等级">
            <div class="level-grid">
              <button
                v-for="level in spaceLevelList"
                :key="level.value"
                class="level-card"
                :class="{ 'is-active': spaceForm.spaceLevel === level.value }"
                type="button"
                @click="spaceForm.spaceLevel = level.value"
              >
                <span class="level-card__name">{{ level.text }}</span>
                <span class="level-card__meta">
                  {{ formatSize(level.maxSize) }} · {{ level.maxCount }} 张
                </span>
                <span v-if="spaceForm.spaceLevel === level.value" class="level-card__check">
                  <CheckCircleFilled />
                </span>
              </button>
            </div>
          </a-form-item>

          <a-form-item v-else label="空间等级">
            <div class="level-locked">
              <span class="chip chip--grad">{{ SPACE_LEVEL_MAP[spaceForm.spaceLevel ?? 0] }}</span>
              <span class="level-locked__tip">如需扩容，请联系管理员在后台调整空间等级</span>
            </div>
          </a-form-item>

          <div class="form-actions">
            <a-button @click="router.back()">取消</a-button>
            <a-button type="primary" html-type="submit" :loading="loading">
              {{ isEdit ? '保存修改' : '创建空间' }}
            </a-button>
          </div>
        </a-form>
      </section>

      <!-- 等级说明 -->
      <aside class="level-info panel">
        <div class="section-title">等级说明</div>
        <p class="level-info__desc">
          空间等级决定存储容量与图片数量上限；团队空间还会叠加成员权限控制。
        </p>
        <div class="level-list">
          <div v-for="level in spaceLevelList" :key="level.value" class="level-row">
            <span class="level-row__badge" :class="`level-row__badge--${level.value}`">
              {{ level.text }}
            </span>
            <div class="level-row__text">
              <b>{{ formatSize(level.maxSize) }} 存储</b>
              <span>最多 {{ level.maxCount }} 张图片</span>
            </div>
          </div>
        </div>
        <div class="level-info__tip">
          <InfoCircleOutlined />
          团队空间的成员权限分为：浏览者 / 编辑者 / 管理员
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import {
  ArrowLeftOutlined,
  CheckCircleFilled,
  InfoCircleOutlined,
} from '@ant-design/icons-vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import {
  addSpaceUsingPost,
  editSpaceUsingPost,
  getSpaceVoByIdUsingGet,
  listSpaceLevelUsingGet,
} from '@/api/spaceController.ts'
import {
  SPACE_LEVEL_ENUM,
  SPACE_LEVEL_MAP,
  SPACE_TYPE_ENUM,
  SPACE_TYPE_MAP,
} from '@/constants/space.ts'
import { formatSize } from '@/utils'

const route = useRoute()
const router = useRouter()

const space = ref<API.SpaceVO>()
const loading = ref(false)
const spaceLevelList = ref<API.SpaceLevel[]>([])

// 表单统一用 SpaceAddRequest，编辑时忽略 spaceLevel
const spaceForm = reactive<API.SpaceAddRequest>({
  spaceName: '',
  spaceLevel: SPACE_LEVEL_ENUM.COMMON,
})

const spaceType = computed(() => {
  // 兼容两种入口参数：侧栏/旧链接用 spaceType，页内入口用 type
  const queryType = route.query?.type ?? route.query?.spaceType
  if (queryType !== undefined && queryType !== '') {
    return Number(queryType)
  }
  if (space.value?.spaceType !== undefined) {
    return space.value.spaceType
  }
  return SPACE_TYPE_ENUM.PRIVATE
})

const isEdit = computed(() => !!route.query?.id)

const fetchSpaceLevelList = async () => {
  const res = await listSpaceLevelUsingGet()
  if (res.data.code === 0 && res.data.data) {
    spaceLevelList.value = res.data.data
  } else {
    message.error('获取空间级别失败，' + res.data.message)
  }
}

const handleSubmit = async () => {
  if (!spaceForm.spaceName) {
    message.warning('请输入空间名称')
    return
  }
  loading.value = true
  try {
    // 编辑：后端 /space/edit 只允许修改空间名称（等级由管理员调整）
    const spaceId = space.value?.id
    const res = spaceId
      ? await editSpaceUsingPost({ id: spaceId, spaceName: spaceForm.spaceName })
      : await addSpaceUsingPost({ ...spaceForm, spaceType: spaceType.value })
    if (res.data.code === 0 && res.data.data) {
      message.success(spaceId ? '保存成功' : '创建成功')
      router.push({ path: spaceId ? `/space/${spaceId}` : `/space/${res.data.data}` })
    } else {
      message.error('操作失败，' + res.data.message)
    }
  } catch (e: any) {
    message.error('操作失败：' + (e?.message ?? '网络异常'))
  }
  loading.value = false
}

const getOldSpace = async () => {
  const id = route.query?.id ? String(route.query.id) : ''
  if (!id) {
    return
  }
  const res = await getSpaceVoByIdUsingGet({ id })
  if (res.data.code === 0 && res.data.data) {
    const data = res.data.data
    space.value = data
    spaceForm.spaceName = data.spaceName
    spaceForm.spaceLevel = data.spaceLevel
  }
}

onMounted(() => {
  fetchSpaceLevelList()
  getOldSpace()
})
</script>

<style scoped>
.space-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 0.75fr);
  gap: var(--gap-4);
  align-items: start;
}

.form-card {
  padding: 24px;
}

.space-form {
  margin-top: 14px;
}

/* 等级选择 */
.level-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.level-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 14px;
  border-radius: var(--r-m);
  border: 1px solid var(--line-strong);
  background: rgba(255, 255, 255, 0.72);
  text-align: left;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.level-card:hover {
  border-color: rgba(52, 125, 112, 0.48);
  transform: translateY(-2px);
  box-shadow: var(--shadow-s);
}

.level-card.is-active {
  border-color: transparent;
  background: var(--grad-brand-soft);
  box-shadow: inset 0 0 0 2px var(--brand-1), var(--shadow-s);
}

.level-card__name {
  font-size: 13.5px;
  font-weight: 750;
  color: var(--ink-1);
}

.level-card__meta {
  font-size: 11.5px;
  color: var(--ink-4);
}

.level-card__check {
  position: absolute;
  top: 10px;
  right: 10px;
  color: var(--brand-1);
  font-size: 15px;
}

.level-locked {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.level-locked__tip {
  font-size: 12px;
  color: var(--ink-4);
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 10px;
}

/* 等级说明 */
.level-info {
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.level-info__desc {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-3);
}

.level-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.level-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: var(--r-m);
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid var(--line-glass);
}

.level-row__badge {
  width: 58px;
  flex: none;
  padding: 4px 0;
  border-radius: 2px;
  text-align: center;
  font-size: 11.5px;
  font-weight: 750;
  color: #fff;
  background: var(--grad-cool);
}

.level-row__badge--1 {
  background: var(--grad-brand);
}

.level-row__badge--2 {
  background: var(--grad-warm);
}

.level-row__text {
  display: flex;
  flex-direction: column;
  line-height: 1.45;
}

.level-row__text b {
  font-size: 13px;
  color: var(--ink-1);
}

.level-row__text span {
  font-size: 11.5px;
  color: var(--ink-4);
}

.level-info__tip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 12px;
  border-radius: var(--r-m);
  background: rgba(52, 125, 112, 0.08);
  border: 1px solid rgba(52, 125, 112, 0.2);
  font-size: 12px;
  line-height: 1.65;
  color: var(--brand-ink);
}

@media (max-width: 1000px) {
  .space-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .level-grid {
    grid-template-columns: 1fr;
  }
}
</style>
