import {request} from './request.js'
import {auth} from '../stores/auth.js'
export const createOrder=input=>auth.mutate('/api/orders',input)
export async function getOrder(id,signal) {
  try{return await request('/api/orders/'+encodeURIComponent(id),{signal})}
  catch(error){if(error.status===401)await auth.initialize();throw error}
}
