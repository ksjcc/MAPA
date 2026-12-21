<template>
  <div class="auth">
    <!-- 左侧视觉区 -->
    <aside class="auth__visual">
      <div class="auth__aurora auth__aurora--1" />
      <div class="auth__aurora auth__aurora--2" />

      <router-link to="/" class="auth__brand">
        <BrandLogo :size="44" />
        <span class="auth__brand-text">
          <b>云图库</b>
          <span>YUN PICTURE</span>
        </span>
      </router-link>

      <div class="auth__copy">
        <span class="auth__badge">灵感图库 · 团队协作</span>
        <h1 class="auth__title">
          把每一张图片<br />
          <span class="auth__title-grad">变成好找的灵感</span>
        </h1>
        <p class="auth__desc">
          忘记文件名也没关系，描述画面就能找到喜欢的图片；
          收藏、整理、分享灵感，让每一份素材都井井有条。
        </p>
      </div>

      <!-- 装饰性产品预览 -->
      <div class="auth__mock">
        <div class="mock__bar">
          <span /><span /><span />
          <em>灵感搜索</em>
        </div>
        <div class="mock__body">
          <div class="mock__query">
            <SearchOutlined />
            秋天氛围，需要咖啡和围巾
          </div>
          <div class="mock__tags">
            <span>咖啡</span><span>围巾</span><span>落叶</span><span>暖阳</span>
          </div>
          <div class="mock__shots">
            <span class="mock__shot mock__shot--1" />
            <span class="mock__shot mock__shot--2" />
            <span class="mock__shot mock__shot--3" />
          </div>
        </div>
      </div>

      <ul class="auth__features">
        <li><span class="auth__feature-dot" />描述画面，轻松找到心仪图片</li>
        <li><span class="auth__feature-dot" />和团队一起收藏、整理灵感</li>
        <li><span class="auth__feature-dot" />一句话，开启配图灵感</li>
      </ul>
    </aside>

    <!-- 右侧表单区 -->
    <main class="auth__panel">
      <div class="auth__card">
        <slot />
      </div>
      <div class="auth__foot">
        <router-link to="/gallery">← 返回公共图库</router-link>
        <span>© {{ year }} 云图库 · 学习演示项目</span>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { SearchOutlined } from '@ant-design/icons-vue'
import BrandLogo from '@/components/ui/BrandLogo.vue'

const year = new Date().getFullYear()
</script>

<style scoped>
.auth {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(420px, 0.92fr);
  min-height: 100vh;
  background: #fff;
}

/* ---------- 左侧视觉 ---------- */
.auth__visual {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: 28px;
  padding: clamp(30px, 4.4vw, 64px);
  color: var(--color-ink);
  background:
    radial-gradient(ellipse at 12% 0%, #efeaff 0%, transparent 55%),
    radial-gradient(ellipse at 88% 100%, #fbf0f4 0%, transparent 55%),
    #fbfaff;
  border-right: 1px solid var(--color-hairline-soft);
}

.auth__aurora {
  position: absolute;
  z-index: -1;
  border-radius: 50%;
  filter: blur(80px);
  pointer-events: none;
}

.auth__aurora--1 {
  top: -18%;
  left: -14%;
  width: 46vw;
  height: 46vw;
  max-width: 620px;
  max-height: 620px;
  background: radial-gradient(circle, rgba(182, 169, 255, 0.5), transparent 66%);
  animation: aurora-drift-1 24s var(--ease) infinite alternate;
}

.auth__aurora--2 {
  right: -16%;
  bottom: -18%;
  width: 40vw;
  height: 40vw;
  max-width: 560px;
  max-height: 560px;
  background: radial-gradient(circle, rgba(243, 199, 216, 0.45), transparent 66%);
  animation: aurora-drift-2 30s var(--ease) infinite alternate;
}

.auth__brand {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  width: fit-content;
  color: var(--color-ink);
}

.auth__brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.auth__brand-text b {
  font-size: 19px;
  font-weight: 780;
  letter-spacing: -0.03em;
}

.auth__brand-text span {
  padding-top: 2px;
  color: var(--color-ash);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.auth__copy {
  max-width: 520px;
  margin-top: 8px;
}

.auth__badge {
  display: inline-block;
  padding: 5px 14px;
  border: 1px solid var(--color-hairline-soft);
  border-radius: var(--r-pill);
  background: #fff;
  color: var(--brand-ink);
  font-size: 11px;
  font-weight: 650;
  letter-spacing: 0.06em;
  box-shadow: var(--shadow-xs);
}

.auth__title {
  margin-top: 18px;
  color: var(--ink-1);
  font-size: clamp(30px, 3.4vw, 46px);
  font-weight: 760;
  line-height: 1.2;
  letter-spacing: -0.045em;
}

.auth__title-grad {
  color: var(--color-primary);
}

.auth__desc {
  margin-top: 14px;
  color: var(--color-body);
  font-size: 13.5px;
  line-height: 1.85;
}

/* 产品预览 */
.auth__mock {
  width: min(100%, 460px);
  overflow: hidden;
  border: 1px solid var(--color-hairline-soft);
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow-m);
  animation: float-y 9s ease-in-out infinite;
}

.mock__bar {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 11px 14px;
  border-bottom: 1px solid var(--color-hairline-soft);
}

.mock__bar span {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--color-stone);
}

.mock__bar span:first-child {
  background: #f3a6b8;
}

.mock__bar span:nth-child(2) {
  background: #f6d9ae;
}

.mock__bar span:nth-child(3) {
  background: #b6a9ff;
}

.mock__bar em {
  margin-left: 8px;
  color: var(--color-ash);
  font-size: 10px;
  font-style: normal;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.mock__body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px;
}

.mock__query {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border: 1px solid var(--color-hairline-soft);
  border-radius: 12px;
  background: var(--color-surface-soft);
  color: var(--color-body);
  font-size: 12.5px;
}

.mock__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.mock__tags span {
  padding: 3px 10px;
  border: 1px solid var(--color-hairline-soft);
  border-radius: 8px;
  background: var(--color-surface-soft);
  color: var(--color-mute);
  font-size: 11px;
}

.mock__shots {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.mock__shot {
  display: block;
  aspect-ratio: 3 / 4;
  border-radius: 10px;
}

.mock__shot--1 {
  background: linear-gradient(145deg, #d8d0ff, #b6a9ff 50%, #8f7bf0);
}

.mock__shot--2 {
  background: linear-gradient(145deg, #ffd9c7, #f3b3c5 50%, #d98fb0);
}

.mock__shot--3 {
  background: linear-gradient(145deg, #c9dcff, #9ec5ff 50%, #6f8fe8);
}

.auth__features {
  display: flex;
  flex-direction: column;
  gap: 9px;
  margin: auto 0 0;
  padding: 0;
  list-style: none;
  color: var(--color-mute);
  font-size: 12.5px;
}

.auth__features li {
  display: flex;
  align-items: center;
  gap: 9px;
}

.auth__feature-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(115, 89, 238, 0.12);
}

/* ---------- 右侧表单 ---------- */
.auth__panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 20px;
  padding: clamp(24px, 4vw, 48px);
  background: #fff;
}

.auth__card {
  width: min(100%, 420px);
  padding: clamp(26px, 3vw, 38px);
  border: 1px solid var(--color-hairline-soft);
  border-radius: 20px;
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.auth__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: min(100%, 420px);
  color: var(--color-ash);
  font-size: 11.5px;
}

.auth__foot a {
  color: var(--color-mute);
}

.auth__foot a:hover {
  color: var(--color-primary);
}

@media (max-width: 960px) {
  .auth {
    grid-template-columns: 1fr;
  }

  .auth__visual {
    display: none;
  }

  .auth__panel {
    min-height: 100vh;
  }
}
</style>
