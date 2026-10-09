// AI辅助：两位金额转换为整数分，避免0.1+0.2浮点误差；只汇总可用商品。
export function summarizeCart(items) {
  let cents=0n,quantity=0
  for(const item of items) {
    if(!item.available) continue
    cents+=BigInt(item.lineTotal.replace('.',''));quantity+=item.quantity
  }
  return {quantity,total:(cents/100n).toString()+'.'+(cents%100n).toString().padStart(2,'0')}
}
export const validQuantity = value => /^\d+$/.test(String(value)) && Number(value)>=1 && Number(value)<=99
