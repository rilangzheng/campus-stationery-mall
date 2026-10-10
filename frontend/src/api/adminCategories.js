import {request} from './request.js'
import {auth} from '../stores/auth.js'
export async function getAdminCategories(signal){
  try{return await request('/api/admin/categories',{signal})}
  catch(e){if(e.status===401 || e.status===403)await auth.initialize();throw e}
}
export function saveCategory(id,body){return auth.mutate('/api/admin/categories'+(id?'/'+encodeURIComponent(id):''),body,id?'PATCH':'POST')}
export function deleteCategory(id){return auth.mutate('/api/admin/categories/'+encodeURIComponent(id),undefined,'DELETE')}
