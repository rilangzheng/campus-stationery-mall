// AI辅助：只依据服务器响应展示结果，网络失败后重新读取订单。
export const orderStatuses={PENDING_PAYMENT:'待付款',PAID:'待发货',SHIPPED:'已发货',COMPLETED:'已完成',CANCELLED:'已取消'}
export function orderQuery(query){
  const page=/^[1-9]\d*$/.test(String(query.page))&&Number(query.page)<=2147483647?Number(query.page):1
  const params=new URLSearchParams({page:String(page),size:'10'})
  if(Object.hasOwn(orderStatuses,query.status))params.set('status',query.status)
  return '/api/orders?'+params
}
export async function runOrderAction(send,read){
  try{return {order:await send(),message:'',uncertain:false}}
  catch(error){
    try{return {order:await read(),message:error.message+' 已重新读取订单，请以当前状态为准。',uncertain:false}}
    catch{return {order:null,message:'操作结果尚未确认，请重新加载订单后再操作。',uncertain:true}}
  }
}
