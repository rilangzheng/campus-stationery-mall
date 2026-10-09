// AI辅助：写请求统一通过账户模块携带CSRF，GET保留取消能力。
import {request} from './request.js'
import {auth} from '../stores/auth.js'
export async function getCart(signal) {
  try {return await request('/api/cart/items',{signal})}
  catch(e) {if(e.status===401) await auth.initialize();throw e}
}
export const addCart = (productId,quantity)=>auth.mutate('/api/cart/items',{productId,quantity})
export const updateCart = (id,quantity)=>auth.mutate('/api/cart/items/'+encodeURIComponent(id),{quantity},'PATCH')
export const deleteCart = (id)=>auth.mutate('/api/cart/items/'+encodeURIComponent(id),undefined,'DELETE')
