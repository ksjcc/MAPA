/** @jsxImportSource react */
import { useEffect, useState, type FormEvent } from 'react'
import { motion, useReducedMotion } from 'motion/react'
import {
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  Camera,
  ChevronRight,
  Image,
  Layers2,
  Menu,
  Palette,
  Search,
  Sparkles,
  WandSparkles,
  X,
} from 'lucide-react'
import galleryImages from '../src/assets/gallery-images.json'
import './yunpicture.css'

interface Props { loggedIn: boolean; userName: string; onNavigate: (path: string) => void }

const images = galleryImages.map((photo) => photo.src)
const curation = [1, 5, 11, 17, 23, 27, 31, 38, 39, 45, 53, 55]
const featureCards = [
  { icon: Search, eyebrow: 'FIND YOUR IMAGE', title: '不用记住名字，描述就能找到。', body: '从颜色、场景、情绪开始，快速搜索属于你的图片灵感。', tint: 'lavender', image: images[11], action: '/gallery' },
  { icon: WandSparkles, eyebrow: 'MAKE IT YOURS', title: 'AI 陪你，把想法变成画面。', body: '对话式获取配图方案，探索更多创作方向。', tint: 'peach', image: images[23], action: '/assistant' },
  { icon: Layers2, eyebrow: 'KEEP EVERYTHING CLOSE', title: '分类、收藏，让好素材更好找。', body: '个人图库与团队空间，把常用视觉素材整理得井井有条。', tint: 'blue', image: images[31], action: '/my_space' },
]

function Logo() {
  return <a className="yp-brand" href="#top" aria-label="云图库首页"><span className="yp-brand-mark"><Image size={20} strokeWidth={2.2} /></span><span className="yp-brand-name">云图库<span>YUN PICTURE</span></span></a>
}

export default function LandingPage({ loggedIn, userName, onNavigate }: Props) {
  const reduceMotion = useReducedMotion()
  const [heroImage, setHeroImage] = useState(0)
  const [query, setQuery] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const enterPath = loggedIn ? '/my_space' : '/user/login?redirect=%2Fmy_space'

  useEffect(() => {
    if (reduceMotion) return
    const timer = window.setInterval(() => setHeroImage((index) => (index + 1) % 6), 4000)
    return () => window.clearInterval(timer)
  }, [reduceMotion])

  const submitSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onNavigate(query.trim() ? `/gallery?searchText=${encodeURIComponent(query.trim())}` : '/gallery')
  }

  return (
    <div id="top" className="yp yp-landing">
      <header className="yp-nav">
        <Logo />
        <nav className={`yp-nav-links ${menuOpen ? 'is-open' : ''}`} aria-label="主导航">
          <a href="#features" onClick={() => setMenuOpen(false)}>探索功能</a>
          <a href="#inspiration" onClick={() => setMenuOpen(false)}>灵感图库</a>
          <a href="#about" onClick={() => setMenuOpen(false)}>关于云图库</a>
        </nav>
        <div className="yp-nav-actions">
          {loggedIn && <span className="yp-nav-welcome">你好，{userName}</span>}
          <button className="yp-button yp-button-quiet yp-nav-login" onClick={() => onNavigate(loggedIn ? '/my_space' : '/user/login')}>
            {loggedIn ? '我的图库' : '登录'}
          </button>
          <button className="yp-button yp-button-primary yp-nav-signup" onClick={() => onNavigate(enterPath)}>
            开始创作 <ArrowUpRight size={16} />
          </button>
          <button className="yp-mobile-menu" aria-label={menuOpen ? '关闭导航' : '打开导航'} onClick={() => setMenuOpen(!menuOpen)}>{menuOpen ? <X /> : <Menu />}</button>
        </div>
      </header>

      <main>
        <section className="yp-hero">
          <div className="yp-hero-copy">
            <motion.div className="yp-kicker" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }}>
              <span className="yp-live-dot" /> 给灵感一个好去处
            </motion.div>
            <motion.h1 initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.08, duration: 0.55 }}>
              让每一张好图，<br />都<span className="yp-word-art">被灵感看见。</span>
            </motion.h1>
            <motion.p className="yp-hero-desc" initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.22 }}>
              收藏图片、发现灵感、整理素材，一处装下你的全部视觉想象。
            </motion.p>
            <motion.form className="yp-search" onSubmit={submitSearch} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.28 }}>
              <Search size={19} />
              <input aria-label="搜索灵感图片" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="搜索一种场景、一种颜色或灵感……" />
              <button className="yp-search-submit" type="submit" aria-label="搜索"><ArrowRight size={19} /></button>
            </motion.form>
            <motion.div className="yp-hero-actions" initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 0.36 }}>
              <button className="yp-button yp-button-primary yp-button-large" onClick={() => onNavigate(enterPath)}>进入我的图库 <ArrowUpRight size={18} /></button>
              <a className="yp-text-link" href="#features">探索更多 <ArrowDown size={15} /></a>
            </motion.div>
            <div className="yp-hero-proof"><span className="yp-proof-icons"><Camera size={17} /><Palette size={17} /><Sparkles size={17} /></span><span>灵感 · 收集 · 创作，一站完成</span></div>
          </div>

          <motion.div className="yp-hero-art" initial={{ opacity: 0, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} transition={{ duration: 0.7, delay: 0.16 }}>
            <div className="yp-art-orbit" />
            <div className="yp-art-sticker"><Sparkles size={20} /><span>好图，<br />一眼就找到。</span></div>
            <motion.div className="yp-photo yp-photo-main" key={`main-${heroImage}`} initial={reduceMotion ? false : { opacity: 0.4, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} transition={{ duration: 0.55 }}>
              <img src={images[curation[heroImage + 3]]} alt="云图库精选视觉灵感" fetchPriority="high" />
              <div className="yp-photo-label"><Sparkles size={14} /> 视觉灵感精选</div>
            </motion.div>
            <motion.div className="yp-photo yp-photo-top" key={`top-${(heroImage + 1) % 6}`} initial={reduceMotion ? false : { opacity: 0, y: 9 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.55 }}><img src={images[curation[heroImage]]} alt="灵感图片" /></motion.div>
            <motion.div className="yp-photo yp-photo-bottom" key={`bottom-${(heroImage + 2) % 6}`} initial={reduceMotion ? false : { opacity: 0, y: -9 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.55 }}><img src={images[curation[(heroImage + 6) % curation.length]]} alt="创作灵感" /></motion.div>
            <div className="yp-art-orbit-note">MAKE ROOM FOR YOUR IDEAS</div>
          </motion.div>
          <a className="yp-scroll-cue" href="#features"><span />向下探索</a>
        </section>

        <section className="yp-strip-section" id="inspiration">
          <div className="yp-section-topline"><span>最近收藏的灵感</span><a href="#features">发现更多 <ArrowRight size={15} /></a></div>
          <div className="yp-image-flow" aria-label="灵感图片精选">
            <motion.div className="yp-image-flow-track" animate={reduceMotion ? undefined : { x: ['0%', '-33.333%'] }} transition={{ duration: 44, ease: 'linear', repeat: Infinity }}>
              {[...curation, ...curation, ...curation].map((photo, index) => <button className="yp-flow-image" key={`${photo}-${index}`} onClick={() => onNavigate('/gallery')} aria-label="探索灵感图片"><img src={images[photo]} loading="lazy" alt="创作灵感" /><span><Sparkles size={13} /> 探索灵感</span></button>)}
            </motion.div>
          </div>
        </section>

        <section className="yp-features" id="features">
          <motion.div className="yp-section-heading" initial={{ opacity: 0, y: 16 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true, amount: 0.5 }}>
            <span className="yp-section-eyebrow">ONE HOME FOR ALL YOUR VISUALS</span>
            <h2>从看到喜欢，<span>到创作发生。</span></h2>
            <p>让图片成为灵感的起点，而不是躺在文件夹里的终点。</p>
          </motion.div>

          <div className="yp-feature-grid">
            {featureCards.map((feature, index) => {
              const Icon = feature.icon
              return <motion.button className={`yp-feature-card yp-feature-${feature.tint}`} key={feature.eyebrow} onClick={() => onNavigate(feature.action)} initial={{ opacity: 0, y: 24 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true, amount: 0.2 }} transition={{ delay: index * 0.1, duration: 0.5 }}>
                <span className="yp-feature-number">0{index + 1}</span>
                <span className="yp-feature-icon"><Icon size={20} /></span>
                <span className="yp-feature-copy"><span className="yp-feature-eyebrow">{feature.eyebrow}</span><span className="yp-feature-title">{feature.title}</span><span className="yp-feature-body">{feature.body}</span></span>
                <span className="yp-feature-shot"><img src={feature.image} loading="lazy" alt="功能灵感配图" /><span className="yp-feature-arrow"><ArrowUpRight size={17} /></span></span>
              </motion.button>
            })}
          </div>

          <motion.section className="yp-create-panel" initial={{ opacity: 0, y: 22 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true, amount: 0.25 }}>
            <div className="yp-create-copy"><span className="yp-create-tag"><Sparkles size={14} /> A LITTLE MORE MAGIC</span><h2>把灵感收好，<br /><span>然后放手创作。</span></h2><p>集中管理图片和灵感素材，按主题整理，也可以从一句话开始寻找配图方案。</p><button className="yp-button yp-button-white" onClick={() => onNavigate(enterPath)}>看看我的图库 <ArrowRight size={17} /></button></div>
            <div className="yp-create-art"><div className="yp-create-swatches"><span /><span /><span /><span /></div><motion.div className="yp-create-polaroid" animate={reduceMotion ? undefined : { y: [0, -9, 0], rotate: [-3, -1, -3] }} transition={{ repeat: Infinity, duration: 5, ease: 'easeInOut' }}><img src={images[39]} alt="等待创作的灵感图片" /><span><Sparkles size={15} /> MAKE SOMETHING GOOD</span></motion.div><div className="yp-create-orb yp-create-orb-one" /><div className="yp-create-orb yp-create-orb-two" /></div>
          </motion.section>

          <motion.div className="yp-bottom-cta" id="about" initial={{ opacity: 0, y: 14 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true }}><div><span className="yp-section-eyebrow">YOUR IDEAS, ALL IN ONE PLACE</span><h2>下一个灵感，等你来收集。</h2></div><button className="yp-button yp-button-primary yp-button-large" onClick={() => onNavigate(enterPath)}>免费开始 <ChevronRight size={18} /></button></motion.div>
        </section>
      </main>

      <footer className="yp-footer"><Logo /><span>把好图，留给好灵感。 © {new Date().getFullYear()} 云图库</span><a href="#top">回到顶部 ↑</a></footer>
    </div>
  )
}
