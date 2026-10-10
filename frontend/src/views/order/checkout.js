// AI辅助：只在本标签页保存尚未确定结果的订单请求；不保存密码/Cookie/CSRF。
const prefix='stationery.checkout.'
export function parseSelection(value) {
  if(typeof value!=='string')return []
  const ids=value.split(',')
  if(ids.length>20 || ids.some(id=>!(/^[1-9]\d{0,18}$/).test(id) || BigInt(id)>9223372036854775807n))return []
  return [...new Set(ids)]
}
export function validateReceiver(input) {
  const errors={},name=input.name?.trim()||'',phone=input.phone?.trim()||'',address=input.address?.trim()||''
  if(!name || name.length>30)errors.name='收货人须为1至30个字符。'
  if(!/^[0-9]{11}$/.test(phone))errors.phone='请输入11位数字手机号。'
  if(!address || address.length>200)errors.address='校园收货地址须为1至200个字符。'
  return errors
}
export function createCheckoutAttempt({storage,uuid,send}) {
  let pending=null,busy=false
  function restore(userId) {
    if(pending?.userId===userId)return structuredClone(pending)
    try {
      const data=JSON.parse(storage.getItem(prefix+userId)||'null'),request=data?.request
      if(data?.userId!==userId || !request || !/^[0-9a-f-]{36}$/.test(request.requestKey) || !Array.isArray(request.items)
        || !request.items.length || request.items.length>20 || request.items.some(i=>parseSelection(i.productId).length!==1 || !Number.isInteger(i.quantity) || i.quantity<1 || i.quantity>99)
        || Object.keys(validateReceiver(request.receiver||{})).length || !Array.isArray(data.preview))return null
      pending=data;return structuredClone(data)
    }catch{return null}
  }
  function clear(userId) {
    if(pending?.userId===userId)pending=null
    try{storage.removeItem(prefix+userId)}catch{}
  }
  async function submit(userId,items,receiver,preview) {
    if(busy)throw new Error('订单正在提交，请稍候。')
    busy=true
    try {
      restore(userId)
      if(pending?.userId!==userId) {
        const request={requestKey:uuid(),items:items.map(i=>({productId:i.productId,quantity:i.quantity})),
          receiver:{name:receiver.name.trim(),phone:receiver.phone.trim(),address:receiver.address.trim()}}
        // API商品均为JSON值，序列化同时去掉Vue Proxy，保持与会话存储相同格式。
        const saved={userId,request,preview:JSON.parse(JSON.stringify(preview))}
        try{storage.setItem(prefix+userId,JSON.stringify(saved))}catch{throw new Error('无法保存订单重试信息，请允许本站使用会话存储后再提交。')}
        pending=saved
      }
      const order=await send(structuredClone(pending.request));clear(userId);return order
    }catch(error){if([400,401,409].includes(error.status))clear(userId);throw error}
    finally{busy=false}
  }
  return {restore,clear,submit}
}
