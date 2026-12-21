import { saveAs } from 'file-saver'

/**
 * 格式化文件大小
 * @param size
 */
export const formatSize = (size?: number) => {
  if (!size) return '未知'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(2) + ' KB'
  if (size < 1024 * 1024 * 1024) return (size / (1024 * 1024)).toFixed(2) + ' MB'
  return (size / (1024 * 1024 * 1024)).toFixed(2) + ' GB'
}

/**
 * 下载图片
 * @param url 图片下载地址
 * @param fileName 要保存为的文件名
 */
export function downloadImage(url?: string, fileName?: string) {
  if (!url) {
    return
  }
  saveAs(url, fileName)
}

/**
 * 将颜色值转换为标准 #RRGGBB 格式
 * 兼容后端返回的 0xRRGGBB / RRGGBB，非法或缺失时返回占位灰
 * @param input
 */
export function toHexColor(input?: string) {
  if (!input) {
    return '#e6e8f0'
  }
  // 去掉 0x 前缀
  const colorValue = input.startsWith('0x') ? input.slice(2) : input
  const parsed = parseInt(colorValue, 16)
  if (Number.isNaN(parsed)) {
    return '#e6e8f0'
  }

  // 将剩余部分解析为十六进制数，再转成 6 位十六进制字符串
  const hexColor = parsed.toString(16).padStart(6, '0')

  // 返回标准 #RRGGBB 格式
  return `#${hexColor}`
}

