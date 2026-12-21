import type { App } from 'vue'

/**
 * vue-cropper 官方包没有提供可用的类型声明（其 lib/index.ts 直接引用了 .vue 文件），
 * 这里通过 tsconfig paths 把该模块的类型指向本文件，只描述项目实际用到的能力。
 */
declare const VueCropper: {
  install: (app: App) => void
}

export default VueCropper
