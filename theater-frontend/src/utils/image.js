/**
 * 图片地址处理
 * <p>
 * 后端上传接口返回的是相对路径（/files/202612/xxx.jpg），
 * 浏览器需要拼上 /api 才能命中后端的静态资源映射（开发环境由 vite 代理转发）。
 * 数据库里如果存的是 http 外链，则原样返回，方便以后换成图床。
 */
const BASE = import.meta.env.VITE_FILE_BASE || '/api'

export function fileUrl(path) {
  if (!path) return ''
  // 已经是完整地址或 data URI，直接用
  if (/^(https?:)?\/\//i.test(path) || path.startsWith('data:')) return path
  // 已经带了 /api 前缀，避免重复拼接
  if (path.startsWith(BASE + '/')) return path
  return BASE + (path.startsWith('/') ? path : '/' + path)
}
