import assert from 'node:assert/strict'

const origin='http://127.0.0.1:'+(process.env.LILJA_PORT || 4184)
async function read(path) {
  const res=await fetch(origin+path)
  assert.equal(res.status,200,path)
  return Buffer.from(await res.arrayBuffer())
}
const html=(await read('/')).toString()
assert.match(html,/莉莉娅时钟/)
for(const path of ['/clock.js','/ui.css'])assert.ok((await read(path)).length>0)
const catalog=JSON.parse(await read('/catalog.json'))
assert.deepEqual([catalog.art.length,catalog.style.length,catalog.face.length],[2,2,20])
const ids=Object.values(catalog).flat().map(it=>it.id)
assert.equal(new Set(ids).size,ids.length)
for(const id of ids){
  const pic=await read('/'+id)
  assert.equal(pic.subarray(0,8).toString('hex'),'89504e470d0a1a0a',id)
}
for(const name of ['chime','breeze']){
  const wave=await read('/'+name+'.wav')
  assert.equal(wave.toString('ascii',0,4),'RIFF')
  assert.equal(wave.readUInt32LE(40),wave.length-44)
}
const calendar=JSON.parse(await read('/calendar.json'))
assert.equal(calendar.lunarStart.length,12)
assert.equal(Object.keys(calendar.terms).length,24)
assert.equal((await fetch(origin+'/README.md')).status,404)
console.log('Preview OK: 24 PNGs, 2 tones, calendar, scripts and static route limits.')
