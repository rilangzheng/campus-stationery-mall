import {request} from './request.js'
import {auth} from '../stores/auth.js'
import {adminOrderQuery} from '../views/admin/adminOrderQuery.js'
export const getAdminOrders=(filters,signal)=>request(adminOrderQuery(filters),{signal})
export const getAdminOrder=(id,signal)=>request('/api/admin/orders/'+encodeURIComponent(id),{signal})
export const shipOrder=id=>auth.mutate('/api/admin/orders/'+encodeURIComponent(id)+'/ship',{})
export const cancelAdminOrder=id=>auth.mutate('/api/admin/orders/'+encodeURIComponent(id)+'/cancel',{})

export const retryNotification=id=>auth.mutate('/api/admin/orders/'+encodeURIComponent(id)+'/notification/retry',{})
