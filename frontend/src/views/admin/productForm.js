export function productInput(form,original=null){
  const name=form.name.trim(),specification=form.specification.trim(),price=String(form.price).trim(),raw=String(form.stock).trim()
  if(!/^[1-9]\d{0,18}$/.test(form.categoryId))throw new Error('请选择商品分类。')
  if(!name || [...name].length>100 || !specification || [...specification].length>100)throw new Error('商品名称与规格须为1至100个字符。')
  if([...form.description].length>5000)throw new Error('商品描述不能超过5000个字符。')
  if(!/^(?:0|[1-9]\d{0,7})(?:\.\d{1,2})?$/.test(price) || Number(price)<=0)throw new Error('价格须为0.01至99999999.99，最多两位小数。')
  if(!/^\d+$/.test(raw) || Number(raw)>1000000)throw new Error('可售库存须为0至1000000的整数。')
  if(!['ON_SALE','OFF_SALE'].includes(form.status))throw new Error('请选择上架或下架状态。')
  const body={categoryId:form.categoryId,name,specification,description:form.description,price,status:form.status}
  if(form.imagePath!==undefined)body.imagePath=form.imagePath
  if(!original || Number(raw)!==original.stock){body.stock=Number(raw);if(original)body.expectedStock=original.stock}
  return body
}
export function adminProductQuery(filters){
  const query=new URLSearchParams({page:String(filters.page || 1),size:'10'})
  if(filters.keyword.trim())query.set('keyword',filters.keyword.trim())
  if(filters.categoryId)query.set('categoryId',filters.categoryId)
  if(filters.status)query.set('status',filters.status)
  return query.toString()
}
