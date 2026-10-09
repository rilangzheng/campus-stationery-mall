// AI辅助：仅允许已实现商城内路径，禁止外部/任意重定向。
export function safeNext(value){return typeof value==='string' && (['/cart','/products'].includes(value)||/^\/products\/[1-9]\d{0,18}$/.test(value))?value:'/products'}
