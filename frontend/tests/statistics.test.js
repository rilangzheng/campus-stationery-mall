import test from 'node:test'
import assert from 'node:assert/strict'
import {statisticsQuery} from '../src/api/statistics.js'
test('销售统计只传日期且要求完整真实区间',()=>{
 assert.equal(statisticsQuery('2026-10-01','2026-10-10'),'/api/admin/statistics/sales?startDate=2026-10-01&endDate=2026-10-10')
 for(const pair of [['',''],['2026-02-30','2026-03-01'],['2026-10-11','2026-10-10']])assert.throws(()=>statisticsQuery(...pair))
})
