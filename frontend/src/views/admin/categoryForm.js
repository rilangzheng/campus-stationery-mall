export function categoryInput(form){
  const name=form.name.trim(),raw=String(form.sortOrder).trim()
  if(!name || [...name].length>50)throw new Error('分类名称须为1至50个字符。')
  if(!/^\d+$/.test(raw) || Number(raw)>9999)throw new Error('排序须为0至9999的整数。')
  return {name,sortOrder:Number(raw)}
}
