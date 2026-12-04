// AI辅助：仅允许已实现商城内路径，禁止外部/任意重定向。
import {parseSelection} from '../order/checkout.js'
export function safeNext(value){
  if(typeof value!=='string')return '/products'
  if(['/cart','/products','/orders','/admin/categories','/admin/products','/admin/customers'].includes(value)||/^\/(products|orders)\/[1-9]\d{0,18}$/.test(value)||/^\/admin\/customers\/[1-9]\d{0,18}$/.test(value))return value
  if(value.startsWith('/checkout?products=')){
    try{if(parseSelection(decodeURIComponent(value.slice('/checkout?products='.length))).length)return value}catch{}
  }
  return '/products'
}
