// 运行：npm test（在 web/ 里）或根目录 npm run test:web。用 Node 自带的 node:test，不用装别的依赖
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { evalAmountExpr, pressAmountKey } from '../src/utils/amountExpr.js'

const press = (keys) => keys.reduce((s, k) => pressAmountKey(s, k), '')

test('加减运算按分计算，没有浮点误差', () => {
  assert.equal(evalAmountExpr('25+18'), 4300)
  assert.equal(evalAmountExpr('12+8'), 2000)
  assert.equal(evalAmountExpr('0.1+0.2'), 30)
  assert.equal(evalAmountExpr('100-12.5+3'), 9050)
  assert.equal(evalAmountExpr('5-10'), -500)
})

test('末尾的运算符先忽略，方便边输边看结果', () => {
  assert.equal(evalAmountExpr('25+'), 2500)
})

test('全角和减号变体也能算', () => {
  assert.equal(evalAmountExpr('25 ＋ 18'), 4300)
  assert.equal(evalAmountExpr('25−18'), 700)
})

test('不合法的算式返回 null', () => {
  for (const s of ['', '.', '1..2', '1.234', '1++2', '1234567890', 'abc']) {
    assert.equal(evalAmountExpr(s), null, s)
  }
})

test('键盘输入规则', () => {
  assert.equal(press(['2', '5', '+', '1', '8']), '25+18')
  assert.equal(press(['+', '5']), '5') // 开头不能是运算符
  assert.equal(press(['0', '5']), '5') // 去掉前导 0
  assert.equal(press(['.', '5']), '0.5')
  assert.equal(press(['1', '.', '2', '3', '4']), '1.23') // 最多两位小数
  assert.equal(press(['1', '+', '-']), '1-') // 连按运算符替换
  assert.equal(press(['1', '.', '.']), '1.')
  assert.equal(press(['1', '.', '+']), '1+')
  assert.equal(press(['1', '+', '.']), '1+0.')
  assert.equal(press(['1', '2', 'back']), '1')
  assert.equal(press(['1', '2', 'clear']), '')
})
