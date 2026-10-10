import {request} from './request.js'
import {auth} from '../stores/auth.js'
import {adminProductQuery} from '../views/admin/productForm.js'
async function read(path,signal){
  try{return await request(path,{signal})}
  catch(e){if(e.status===401 || e.status===403)await auth.initialize();throw e}
}
export const getAdminProducts=(filters,signal)=>read('/api/admin/products?'+adminProductQuery(filters),signal)
export const getAdminProduct=(id,signal)=>read('/api/admin/products/'+encodeURIComponent(id),signal)
export const saveProduct=(id,body)=>auth.mutate('/api/admin/products'+(id?'/'+encodeURIComponent(id):''),body,id?'PATCH':'POST')
export const deleteProduct=id=>auth.mutate('/api/admin/products/'+encodeURIComponent(id),undefined,'DELETE')
