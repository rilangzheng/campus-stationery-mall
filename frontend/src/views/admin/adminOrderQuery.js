import {orderStatuses} from '../order/lifecycle.js'
export function adminOrderQuery(filters={}){
 const p=new URLSearchParams({page:String(/^[1-9]\d*$/.test(String(filters.page))&&Number(filters.page)<=2147483647?Number(filters.page):1),size:'10'})
 if(filters.status){if(!Object.hasOwn(orderStatuses,filters.status))throw new Error('请选择有效订单状态。');p.set('status',filters.status)}
 const no=filters.orderNo?.trim();if(no){if(!/^[0-9a-f]{32}$/.test(no))throw new Error('订单号须为32位小写十六进制编号。');p.set('orderNo',no)}
 const {startDate:a,endDate:b}=filters
 if(a||b){
  const valid=s=>typeof s==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(s)&&s.slice(0,4)>='1000'&&s.slice(0,4)<='9998'&&Number.isFinite(Date.parse(s))&&new Date(s).toISOString().slice(0,10)===s
  if(!valid(a)||!valid(b)||a>b)throw new Error('请填写完整有效的日期范围，开始日不能晚于结束日。')
  p.set('startDate',a);p.set('endDate',b)
 }
 return '/api/admin/orders?'+p
}
