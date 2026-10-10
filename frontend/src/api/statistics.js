import {request} from './request.js'
import {adminOrderQuery} from '../views/admin/adminOrderQuery.js'
export function statisticsQuery(startDate,endDate){
 if(!startDate||!endDate)throw new Error('请填写开始日期和结束日期。')
 adminOrderQuery({startDate,endDate})
 return '/api/admin/statistics/sales?'+new URLSearchParams({startDate,endDate})
}
export const getSales=(start,end,signal)=>request(statisticsQuery(start,end),{signal})
