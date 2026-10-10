import {request} from './request.js'
import {auth} from '../stores/auth.js'
export const createOrder=input=>auth.mutate('/api/orders',input)
export const mockPayOrder=id=>auth.mutate('/api/orders/'+encodeURIComponent(id)+'/mock-payment',{})
export const cancelOrder=id=>auth.mutate('/api/orders/'+encodeURIComponent(id)+'/cancel',{})
export const confirmReceiptOrder=id=>auth.mutate('/api/orders/'+encodeURIComponent(id)+'/confirm-receipt',{})
export async function getOrders(path,signal){
  try{return await request(path,{signal})}
  catch(error){if(error.status===401)await auth.initialize();throw error}
}
export async function getOrder(id,signal) {
  try{return await request('/api/orders/'+encodeURIComponent(id),{signal})}
  catch(error){if(error.status===401)await auth.initialize();throw error}
}
