<template>
  <div id="assistantPage" class="page assistant-page">
    <div class="assistant-page__toolbar">
      <a-button @click="clearChat">
        <template #icon><DeleteOutlined /></template>
        清空对话
      </a-button>
    </div>

    <div class="assistant">
      <!-- 对话区 -->
      <section class="chat">
        <div ref="scrollRef" class="chat__scroll">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="msg"
            :class="`msg--${msg.role}`"
          >
            <div v-if="msg.role !== 'assistant'" class="msg__avatar">
              <a-avatar :size="30" :src="loginUserStore.loginUser.userAvatar">
                {{ (loginUserStore.loginUser.userName ?? '我').slice(0, 1) }}
              </a-avatar>
            </div>
            <div class="msg__body">
              <div class="msg__bubble">
                <span class="msg__text">{{ msg.content }}</span>
              </div>
              <div v-if="msg.resultGroups?.length" class="result-groups">
                <section
                  v-for="group in msg.resultGroups"
                  :key="group.id"
                  class="result-group"
                >
                  <div class="result-group__head">
                    <span>{{ group.name }}</span>
                    <span>{{ group.pictures.length }} 张精选</span>
                  </div>
                  <div class="result-group__grid">
                    <button
                      v-for="(picture, index) in group.pictures"
                      :key="picture.id ?? `${group.id}-${index}`"
                      class="result-card"
                      type="button"
                      @click="openPicture(picture, msg)"
                    >
                      <img
                        v-if="picture.thumbnailUrl || picture.url"
                        :src="picture.thumbnailUrl ?? picture.url"
                        :alt="picture.name ?? '图库图片'"
                        loading="lazy"
                      />
                      <span class="result-card__name">{{ picture.name || '查看图片' }}</span>
                    </button>
                  </div>
                </section>
              </div>
              <span class="msg__time">{{ msg.time }}</span>
            </div>
          </div>

          <!-- 思考中 -->
          <div v-if="pending" class="msg msg--assistant">
            <div class="msg__body">
              <div class="msg__bubble msg__bubble--typing">
                <span class="typing"><i /><i /><i /></span>
                <span class="typing__label">正在为你整理思路与素材…</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 快捷问题 -->
        <div v-if="messages.length <= 1" class="chat__quick">
          <span class="chat__quick-label">你可以这样问</span>
          <button
            v-for="prompt in quickPrompts"
            :key="prompt"
            class="quick"
            type="button"
            @click="ask(prompt)"
          >
            {{ prompt }}
          </button>
        </div>

        <!-- 输入 -->
        <div class="composer">
          <div class="composer__workspace">
            <span class="composer__workspace-label"><AppstoreOutlined /> 工作区</span>
            <a-select
              v-if="spaceOptions.length"
              v-model:value="spaceId"
              class="composer__workspace-select"
              placeholder="全部图库（默认）"
              allow-clear
              size="small"
              :options="spaceOptions"
            />
            <span v-else class="composer__workspace-empty">
              暂无可用工作区，将检索全部图库
            </span>
          </div>
          <div class="composer__row">
            <a-textarea
              v-model:value="input"
              class="composer__input"
              :auto-size="{ minRows: 1, maxRows: 5 }"
              placeholder="描述你想找的图片，或说说需要的帮助…"
              :disabled="pending"
              @press-enter="onEnter"
            />
            <a-button
              type="primary"
              class="composer__send"
              :loading="pending"
              :disabled="!input.trim()"
              @click="send"
            >
              <template #icon><SendOutlined /></template>
              发送
            </a-button>
          </div>
        </div>
      </section>

      <!-- 历史对话（可收起 / 展开） -->
      <aside v-if="!historyCollapsed" class="side side--history">
        <div class="history-panel panel">
          <div class="history-panel__head">
            <span class="history-panel__title">历史对话</span>
            <div class="history-panel__actions">
              <a-button type="primary" size="small" @click="newConversation">
                <template #icon><PlusOutlined /></template>
                新对话
              </a-button>
              <a-tooltip title="收起历史对话">
                <a-button size="small" class="history-toggle" @click="toggleHistory">
                  <template #icon><DoubleRightOutlined /></template>
                </a-button>
              </a-tooltip>
            </div>
          </div>
          <div v-if="!sortedConversations.length" class="history-panel__empty">
            <MessageOutlined />
            <span>还没有历史对话</span>
          </div>
          <div v-else class="history-panel__list">
            <button
              v-for="conv in sortedConversations"
              :key="conv.id"
              type="button"
              class="history-item"
              :class="{ 'is-active': conv.id === currentConversationId }"
              @click="switchConversation(conv.id)"
            >
              <span class="history-item__icon"><MessageOutlined /></span>
              <span class="history-item__body">
                <b>{{ conv.title }}</b>
                <small>
                  {{ dayjs(conv.updatedAt).format('MM-DD HH:mm') }} · {{ conv.messages.length }} 条消息
                </small>
              </span>
              <span
                class="history-item__delete"
                title="删除对话"
                @click.stop="deleteConversation(conv.id)"
              >
                <DeleteOutlined />
              </span>
            </button>
          </div>
        </div>
      </aside>
      <aside v-else class="side side--history is-collapsed">
        <a-tooltip title="展开历史对话" placement="left">
          <button type="button" class="history-expand" @click="toggleHistory">
            <DoubleLeftOutlined />
            <span class="history-expand__label">历史对话</span>
          </button>
        </a-tooltip>
      </aside>
    </div>
    <PictureDetailModal ref="detailModalRef" @deleted="onDetailDeleted" />
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import {
  AppstoreOutlined,
  DeleteOutlined,
  DoubleLeftOutlined,
  DoubleRightOutlined,
  MessageOutlined,
  PlusOutlined,
  SendOutlined,
} from '@ant-design/icons-vue'
import PictureDetailModal from '@/components/PictureDetailModal.vue'
import { agentChatUsingPost } from '@/api/agentController.ts'
import { parseIntentUsingPost } from '@/api/planController.ts'
import { listPictureVoByPageUsingPost } from '@/api/pictureController.ts'
import { listSpaceVoByPageUsingPost } from '@/api/spaceController.ts'
import { useLoginUserStore } from '@/stores/useLoginUserStore.ts'

const loginUserStore = useLoginUserStore()
const router = useRouter()

interface PictureResultGroup {
  id: string
  name: string
  pictures: API.PictureVO[]
}

interface ChatMessage {
  id: number
  role: 'user' | 'assistant'
  content: string
  time: string
  resultGroups?: PictureResultGroup[]
}

interface AssistantConversation {
  id: string
  title: string
  messages: ChatMessage[]
  createdAt: number
  updatedAt: number
  spaceId?: number | string
}

const STORAGE_KEY = 'yunpicture-assistant-state-v1'
const WELCOME_TEXT =
  '你好，欢迎来到云图库。\n告诉我你正在寻找什么样的画面，或这张图片准备放在哪里，我会从图库中为你挑选合适的素材。\n也可以让我帮你了解图库内容、整理灵感。'

const input = ref('')
const pending = ref(false)
const scrollRef = ref<HTMLElement>()

// ---------- 历史对话栏收起 / 展开 ----------
const HISTORY_COLLAPSED_STORAGE_KEY = 'yunpicture-assistant-history-collapsed'
const historyCollapsed = ref(false)
try {
  historyCollapsed.value = localStorage.getItem(HISTORY_COLLAPSED_STORAGE_KEY) === '1'
} catch {
  // 忽略本地存储不可用的情况
}
const toggleHistory = () => {
  historyCollapsed.value = !historyCollapsed.value
  try {
    localStorage.setItem(HISTORY_COLLAPSED_STORAGE_KEY, historyCollapsed.value ? '1' : '0')
  } catch {
    // 忽略本地存储不可用的情况
  }
}

// 工作区列表
const spaceId = ref<number | string>()
const spaceList = ref<API.SpaceVO[]>([])
const spaceOptions = computed(() =>
  spaceList.value.map((space) => ({
    label: space.spaceName ?? `空间 ${space.id}`,
    value: space.id,
  })),
)

const fetchSpaces = async () => {
  const userId = loginUserStore.loginUser.id
  if (!userId) {
    return
  }
  const res = await listSpaceVoByPageUsingPost({
    userId,
    current: 1,
    pageSize: 20,
  })
  if (res.data.code === 0 && res.data.data) {
    spaceList.value = res.data.data.records ?? []
  }
}

const createWelcomeMessage = (): ChatMessage => ({
  id: Date.now() + Math.floor(Math.random() * 1000),
  role: 'assistant',
  content: WELCOME_TEXT,
  time: dayjs().format('HH:mm'),
})

const nextConversationId = () =>
  `conv-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`

const createConversation = (): AssistantConversation => {
  const now = Date.now()
  return {
    id: nextConversationId(),
    title: '新对话',
    messages: [createWelcomeMessage()],
    createdAt: now,
    updatedAt: now,
    spaceId: spaceId.value,
  }
}

const conversations = ref<AssistantConversation[]>([])
const currentConversationId = ref('')
const currentConversation = computed(() =>
  conversations.value.find((conversation) => conversation.id === currentConversationId.value),
)
const messages = computed<ChatMessage[]>(() => currentConversation.value?.messages ?? [])
const sortedConversations = computed(() =>
  [...conversations.value].sort((a, b) => b.updatedAt - a.updatedAt),
)

const loadConversations = () => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return
    }
    const saved = JSON.parse(raw) as {
      currentConversationId?: string
      conversations?: AssistantConversation[]
    }
    if (!Array.isArray(saved.conversations) || !saved.conversations.length) {
      return
    }
    conversations.value = saved.conversations.map((conversation) => ({
      ...conversation,
      title: conversation.title || '历史对话',
      messages:
        Array.isArray(conversation.messages) && conversation.messages.length
          ? conversation.messages
          : [createWelcomeMessage()],
      createdAt: conversation.createdAt || Date.now(),
      updatedAt: conversation.updatedAt || Date.now(),
    }))
    currentConversationId.value =
      saved.currentConversationId &&
      conversations.value.some((conversation) => conversation.id === saved.currentConversationId)
        ? saved.currentConversationId
        : conversations.value[0].id
    const active = currentConversation.value
    if (active?.spaceId !== undefined) {
      spaceId.value = active.spaceId
    }
  } catch {
    // 历史记录损坏时忽略，使用新对话
  }
}

const persistConversations = () => {
  try {
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({
        currentConversationId: currentConversationId.value,
        conversations: conversations.value,
      }),
    )
  } catch {
    // localStorage 不可用或容量不足时忽略
  }
}

const ensureConversation = () => {
  if (!conversations.value.length) {
    const conversation = createConversation()
    conversations.value.unshift(conversation)
    currentConversationId.value = conversation.id
    return
  }
  if (!currentConversation.value) {
    currentConversationId.value = sortedConversations.value[0]?.id ?? ''
  }
}

loadConversations()
ensureConversation()

watch([conversations, currentConversationId], persistConversations, { deep: true })

watch(spaceId, (value) => {
  const conversation = currentConversation.value
  if (conversation) {
    conversation.spaceId = value
  }
})

const scrollToBottom = async () => {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

const quickPrompts = [
  '帮我分析一下图库里都有什么内容',
  '找几张秋天氛围、适合做海报的图',
  '推荐一些适合咖啡品牌公众号封面的素材',
  '给我一个图库整理的归档建议',
]

const isPictureSearchRequest = (text: string) =>
  /(?:找|搜索|查找|寻找|推荐|配图|挑选|搜一搜).{0,24}(?:图片|配图|素材|海报|封面|照片|壁纸|背景图|图)|(?:图片|配图|素材|海报|封面|照片|壁纸|背景图).{0,12}(?:找|搜索|推荐|配|挑选|适合)/.test(
    text,
  )

const newConversation = () => {
  if (pending.value) {
    message.warning('正在生成回复，请稍候')
    return
  }
  const current = currentConversation.value
  if (current && !current.messages.some((item) => item.role === 'user')) {
    input.value = ''
    scrollToBottom()
    return
  }
  const conversation = createConversation()
  conversations.value.unshift(conversation)
  currentConversationId.value = conversation.id
  input.value = ''
  scrollToBottom()
}

const switchConversation = (id: string) => {
  if (id === currentConversationId.value) {
    return
  }
  if (pending.value) {
    message.warning('正在生成回复，请稍候')
    return
  }
  const conversation = conversations.value.find((item) => item.id === id)
  if (!conversation) {
    return
  }
  currentConversationId.value = id
  spaceId.value = conversation.spaceId
  input.value = ''
  scrollToBottom()
}

const deleteConversation = (id: string) => {
  if (pending.value) {
    message.warning('正在生成回复，请稍候')
    return
  }
  const index = conversations.value.findIndex((conversation) => conversation.id === id)
  if (index < 0) {
    return
  }
  conversations.value.splice(index, 1)
  if (!conversations.value.length) {
    const conversation = createConversation()
    conversations.value.push(conversation)
    currentConversationId.value = conversation.id
    return
  }
  if (currentConversationId.value === id) {
    const nextConversation = sortedConversations.value[0]
    currentConversationId.value = nextConversation.id
    spaceId.value = nextConversation.spaceId
    scrollToBottom()
  }
}

const clearChat = () => {
  if (pending.value) {
    return
  }
  const conversation = currentConversation.value
  if (!conversation) {
    return
  }
  conversation.messages = [createWelcomeMessage()]
  conversation.title = '新对话'
  conversation.updatedAt = Date.now()
  input.value = ''
  message.success('对话已清空')
}

const send = async () => {
  const content = input.value.trim()
  if (!content || pending.value) {
    return
  }
  ensureConversation()
  const conversation = currentConversation.value
  if (!conversation) {
    return
  }
  const conversationId = conversation.id
  const selectedSpaceId = spaceId.value
  conversation.spaceId = selectedSpaceId
  conversation.messages.push({
    id: Date.now(),
    role: 'user',
    content,
    time: dayjs().format('HH:mm'),
  })
  if (!conversation.title || conversation.title === '新对话') {
    conversation.title = content.length > 24 ? `${content.slice(0, 24)}…` : content
  }
  conversation.updatedAt = Date.now()
  input.value = ''
  pending.value = true
  scrollToBottom()

  let reply = '我暂时没有拿到结果，请稍后再试一次。'
  let resultGroups: PictureResultGroup[] | undefined
  try {
    let intent: API.SearchIntent | undefined
    const pictureSearchRequest = isPictureSearchRequest(content)
    if (pictureSearchRequest) {
      try {
        const parsed = await parseIntentUsingPost({ query: content })
        if (parsed.data.code === 0) {
          intent = parsed.data.data
        }
      } catch {
        // 意图识别暂不可用时，仍保留普通对话入口。
      }
    }

    // 只有明确提出找图或配图时才执行分组推荐，避免把普通问答误路由成搜索。
    if (pictureSearchRequest && intent?.task === 'SEARCH') {
      const groups = intent.groups?.length
        ? intent.groups.slice(0, 3)
        : [{ id: 1, name: '为你推荐', keywords: [content] }]
      const fetchedGroups = await Promise.all(
        groups.map(async (group, index): Promise<PictureResultGroup> => {
          const keywords = group.keywords?.filter(Boolean).slice(0, 2) ?? [content]
          const searches = keywords.flatMap((keyword) => [
            { searchText: keyword },
            { tags: [keyword] },
          ])
          const results = await Promise.all(
            searches.map(async (search) => {
              try {
                const found = await listPictureVoByPageUsingPost({
                  current: 1,
                  pageSize: 6,
                  ...search,
                  ...(selectedSpaceId ? { spaceId: selectedSpaceId } : {}),
                })
                return found.data.code === 0 ? found.data.data?.records ?? [] : []
              } catch {
                return []
              }
            }),
          )
          const uniquePictures = new Map<string | number, API.PictureVO>()
          results.flat().forEach((picture) => {
            if (picture.id) uniquePictures.set(picture.id, picture)
          })
          return {
            id: `${group.id ?? index + 1}-${index}`,
            name: group.name || `推荐方向 ${index + 1}`,
            pictures: [...uniquePictures.values()].slice(0, 6),
          }
        }),
      )
      resultGroups = fetchedGroups.filter((group) => group.pictures.length)
      reply = resultGroups.length
        ? '我根据你的需求，整理了几个适合的视觉方向。看看这些图片里有没有你喜欢的灵感。'
        : '暂时没有找到合适的图片。你可以换个主题或画面描述再试试。'
    } else {
      const res = await agentChatUsingPost({
        message: content,
        spaceId: selectedSpaceId,
      })
      reply = res.data.code === 0
        ? res.data.data || '我已经收到你的消息，还想了解更多的话可以接着告诉我。'
        : `这次没有处理成功。${res.data.message ? ` ${res.data.message}` : '请稍后再试。'}`
    }
  } catch {
    reply = '刚才没有顺利完成，请稍后再试一次。'
  } finally {
    const target = conversations.value.find((item) => item.id === conversationId)
    if (target) {
      target.messages.push({
        id: Date.now() + Math.floor(Math.random() * 1000),
        role: 'assistant',
        content: reply,
        resultGroups,
        time: dayjs().format('HH:mm'),
      })
      target.updatedAt = Date.now()
    }
    pending.value = false
    scrollToBottom()
  }
}

// ---------- 图片详情弹窗 ----------
const detailModalRef = ref()
const openPicture = (picture: API.PictureVO, msg: ChatMessage) => {
  const allPictures = (msg.resultGroups ?? []).flatMap((group) => group.pictures ?? [])
  detailModalRef.value?.open(picture, allPictures)
}
const onDetailDeleted = (id: number | string) => {
  const conversation = currentConversation.value
  if (!conversation) {
    return
  }
  conversation.messages.forEach((msg) => {
    if (!msg.resultGroups?.length) {
      return
    }
    msg.resultGroups = msg.resultGroups
      .map((group) => ({
        ...group,
        pictures: group.pictures.filter((picture) => picture.id !== id),
      }))
      .filter((group) => group.pictures.length > 0)
  })
}

const onEnter = (e: KeyboardEvent) => {
  if (!e.shiftKey) {
    e.preventDefault()
    send()
  }
}

const ask = (prompt: string) => {
  input.value = prompt
  send()
}

onMounted(() => {
  fetchSpaces()
  scrollToBottom()
})
</script>

<style scoped>
.assistant-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-top: 12px;
  padding-bottom: 14px;
}

.assistant-page__toolbar {
  flex: none;
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}

.space-select {
  min-width: 190px;
}

.assistant {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 0;
  align-items: stretch;
  overflow: hidden;
}

/* 聊天容器 */
.chat {
  flex: 1 1 0;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-width: 0;
  min-height: 0;
  border-radius: var(--r-l);
  background: var(--color-surface-elevated);
  border: 1px solid var(--line-glass);
  box-shadow: 0 14px 44px rgba(54, 67, 59, 0.07);
  overflow: hidden;
}

.chat__scroll {
  flex: 1;
  overflow-y: auto;
  padding: 26px clamp(18px, 3vw, 34px);
  display: flex;
  flex-direction: column;
  gap: 18px;
}

/* 消息：左侧对话区统一宽度、圆角与间距 */
.msg {
  display: flex;
  gap: 10px;
  width: 100%;
  max-width: 100%;
  animation: fade-up 0.35s var(--ease) both;
}

.msg--user {
  margin-left: auto;
  flex-direction: row-reverse;
}

.msg__avatar {
  flex: none;
  padding-top: 2px;
}

.msg__body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  max-width: min(820px, calc(100% - 42px));
}

.msg--user .msg__body {
  align-items: flex-end;
}

.msg__bubble {
  padding: 10px 14px;
  border-radius: 10px;
  background: #f7f7f2;
  border: 1px solid var(--line-glass);
  box-shadow: 0 4px 14px rgba(54, 67, 59, 0.035);
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--ink-2);
}

.msg--user .msg__bubble {
  background: var(--grad-brand);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 12px 24px -18px rgba(74, 94, 84, 0.7);
}

.msg__text {
  white-space: pre-wrap;
  word-break: break-word;
}

.msg__time {
  font-size: 10.5px;
  color: var(--ink-4);
  padding-inline: 4px;
}

.result-groups {
  width: 100%;
  display: grid;
  gap: 10px;
  margin-top: 8px;
}

.result-group {
  min-width: 0;
  padding: 12px;
  border: 1px solid var(--line-glass);
  border-radius: 10px;
  background: rgba(255, 254, 250, 0.92);
}

.result-group__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  color: var(--ink-2);
  font-size: 12px;
  font-weight: 700;
}

.result-group__head span:last-child {
  color: var(--ink-4);
  font-size: 11px;
  font-weight: 500;
}

.result-group__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(104px, 1fr));
  gap: 8px;
}

.result-card {
  position: relative;
  min-width: 0;
  aspect-ratio: 1.25;
  padding: 0;
  overflow: hidden;
  border: 0;
  border-radius: 2px;
  background: var(--color-surface-card);
  cursor: pointer;
}

.result-card img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s var(--ease);
}

.result-card:hover img {
  transform: scale(1.045);
}

.result-card__name {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  overflow: hidden;
  padding: 18px 8px 7px;
  background: linear-gradient(transparent, rgba(39, 49, 44, 0.72));
  color: #fffefa;
  font-size: 10px;
  text-align: left;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 思考中 */
.msg__bubble--typing {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.typing {
  display: inline-flex;
  gap: 4px;
}

.typing i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-primary);
  animation: typing-bounce 1.1s var(--ease) infinite;
}

.typing i:nth-child(2) {
  animation-delay: 0.15s;
}

.typing i:nth-child(3) {
  animation-delay: 0.3s;
}

.typing__label {
  font-size: 12px;
  color: var(--ink-4);
}

@keyframes typing-bounce {
  0%,
  100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  40% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

/* 快捷问题 */
.chat__quick {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 0 22px 14px;
}

.chat__quick-label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink-4);
  align-self: center;
}

.quick {
  padding: 6px 13px;
  border-radius: var(--r-pill);
  border: 1px solid rgba(52, 125, 112, 0.2);
  background: linear-gradient(120deg, rgba(52, 125, 112, 0.09), rgba(139, 195, 180, 0.06));
  color: #245f55;
  font-size: 12px;
  font-weight: 650;
  cursor: pointer;
  transition: all var(--dur-2) var(--ease);
}

.quick:hover {
  background: rgba(52, 125, 112, 0.15);
  transform: translateY(-1px);
}

/* 输入框 */
.composer {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px 18px;
  border-top: 1px solid var(--line);
  background: #fafaf6;
}

.composer__workspace {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.composer__workspace-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--ink-4);
}

.composer__workspace-select {
  width: 220px;
}

.composer__workspace-empty {
  font-size: 11.5px;
  color: var(--ink-4);
}

.composer__row {
  display: flex;
  align-items: flex-end;
  gap: 10px;
}

.composer__input {
  flex: 1;
  border-radius: var(--r-m) !important;
  padding: 10px 14px !important;
  resize: none;
  background: #fff !important;
}

.composer__send {
  align-self: flex-end;
  height: 42px;
  border-radius: var(--r-s);
  padding-inline: 20px;
}

/* 侧栏：与左侧对话区等高 */
.side {
  height: 100%;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-right: 2px;
}

.side--history {
  flex: none;
  width: 300px;
  max-width: 40%;
  padding-right: 0;
  overflow: hidden;
}

.side--history.is-collapsed {
  width: 48px;
  max-width: none;
}

.history-expand {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  height: 100%;
  padding: 12px 0;
  border-radius: var(--r-l);
  border: 1px solid var(--line-glass);
  background: var(--color-surface-elevated);
  color: var(--ink-2);
  font: inherit;
  cursor: pointer;
  transition: color var(--dur-2) var(--ease), border-color var(--dur-2) var(--ease);
}

.history-expand:hover {
  color: var(--color-primary);
  border-color: rgba(52, 125, 112, 0.35);
}

.history-expand__label {
  writing-mode: vertical-rl;
  letter-spacing: 0.18em;
  font-size: 12px;
  font-weight: 700;
}

.history-panel__actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.history-panel {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 14px;
  border-radius: var(--r-l);
  background: var(--color-surface-elevated);
}

.history-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.history-panel__title {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.03em;
  color: var(--ink-2);
}

.history-panel__empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--ink-4);
  font-size: 12px;
}

.history-panel__list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-right: 2px;
}

.history-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background var(--dur-2) var(--ease), border-color var(--dur-2) var(--ease);
}

.history-item:hover {
  background: rgba(19, 26, 66, 0.04);
}

.history-item.is-active {
  background: var(--grad-brand-soft);
  border-color: rgba(52, 125, 112, 0.2);
}

.history-item__icon {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 2px;
  background: rgba(19, 26, 66, 0.05);
  color: var(--brand-1);
  font-size: 12px;
}

.history-item__body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.history-item__body b {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12.5px;
  color: var(--ink-1);
}

.history-item__body small {
  font-size: 10.5px;
  color: var(--ink-4);
}

.history-item__delete {
  flex: none;
  color: var(--ink-4);
  font-size: 12px;
  opacity: 0;
  cursor: pointer;
  transition: opacity var(--dur-2) var(--ease), color var(--dur-2) var(--ease);
}

.history-item:hover .history-item__delete {
  opacity: 1;
}

.history-item__delete:hover {
  color: #dc2626;
}

.side__card {
  flex: none;
  padding: 14px;
  border-radius: var(--r-l);
  background: var(--color-surface-elevated);
}

.side__card:first-child,
.side__card--tips {
  background: var(--color-surface-elevated);
}

.side__title {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.03em;
  color: var(--ink-2);
  margin-bottom: 12px;
}

.tool {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 8px 0;
}

.tool + .tool {
  border-top: 1px solid var(--line);
}

.tool__icon {
  width: 32px;
  height: 32px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 2px;
  font-size: 14px;
}

.tool__icon--sage {
  background: #ffe5d9;
  color: #a95f48;
}

.tool__icon--blue {
  background: #e6eff2;
  color: #587982;
}

.tool__icon--mauve {
  background: #eee4f4;
  color: #347d70;
}

.tool__text {
  display: flex;
  flex-direction: column;
  line-height: 1.45;
  min-width: 0;
}

.tool__text b {
  font-size: 13px;
  color: var(--ink-1);
}

.tool__text span {
  font-size: 11.5px;
  color: var(--ink-4);
}

.tips {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--ink-3);
}

@media (max-width: 1000px) {
  .assistant {
    flex-direction: column;
    overflow-y: auto;
  }

  .chat {
    flex: none;
    height: min(620px, 60vh);
    min-height: 360px;
    width: 100%;
  }

  .side {
    height: auto;
    overflow: visible;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .side--history {
    width: 100%;
    max-width: none;
    height: 320px;
    flex-direction: column;
    flex-wrap: nowrap;
    overflow: hidden;
  }

  .side--history.is-collapsed {
    width: 100%;
    height: auto;
  }

  .history-expand {
    flex-direction: row;
    width: 100%;
    height: 44px;
    padding: 0 14px;
    gap: 8px;
  }

  .history-expand__label {
    writing-mode: horizontal-tb;
    letter-spacing: 0;
  }

  .history-panel {
    width: 100%;
  }

  .side__card {
    flex: 1 1 240px;
  }
}

@media (max-width: 640px) {
  .chat {
    min-height: 340px;
    height: 58vh;
  }

  .chat__scroll {
    padding: 18px 13px;
  }

  .msg {
    max-width: 100%;
  }

  .msg__body {
    max-width: calc(100% - 38px);
  }

  .result-group__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .chat__quick {
    padding-inline: 14px;
  }

  .composer {
    padding: 12px;
  }
}
</style>
