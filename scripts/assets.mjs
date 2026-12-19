import {copyFileSync, mkdirSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'
import {fileURLToPath} from 'node:url'
import {landscape, pattern, sticker} from './art.mjs'

const project=fileURLToPath(new URL('..',import.meta.url))
const name=process.argv[2] ?? 'preview'
if (!/^(preview|package-[0-9]+)$/.test(name)) throw new Error('Unexpected build folder')
const base=join(project,'build',name)
const output=join(base,'assets')
const sounds=join(base,'res','raw')
mkdirSync(output,{recursive:true})
mkdirSync(sounds,{recursive:true})
const catalog={art:[],style:[],face:[]}
function add(kind,key,name,image) {
  const id=kind+'_'+key+'.png'
  writeFileSync(join(output,id),image)
  catalog[kind].push({id,key,name})
}
add('art','wink','晨光山谷',landscape(false))
add('art','dusk','月色山谷',landscape(true))
add('style','blush','樱粉',pattern(false))
add('style','mint','晴蓝',pattern(true))
for (let i=0;i<20;i++) add('face',String(i).padStart(2,'0'),'小太阳 '+(i+1),sticker(i))
writeFileSync(join(output,'catalog.json'),JSON.stringify(catalog))
copyFileSync(join(project,'app/src/main/calendar.json'),join(output,'calendar.json'))
for (const doc of ['THIRD_PARTY_NOTICES.md','licenses/Apache-2.0.txt','LICENSE']) {
  copyFileSync(join(project,doc),join(output,doc.split('/').at(-1)))
}

// 24 kHz mono PCM. The short attack and trailing silence keep the loop gentle.
function tone(notes,beat) {
  const rate=24000
  const count=Math.round(rate*(notes.length*beat+1.2))
  const wav=Buffer.alloc(44+count*2)
  wav.write('RIFF',0)
  wav.writeUInt32LE(wav.length-8,4)
  wav.write('WAVEfmt ',8)
  wav.writeUInt32LE(16,16)
  wav.writeUInt16LE(1,20)
  wav.writeUInt16LE(1,22)
  wav.writeUInt32LE(rate,24)
  wav.writeUInt32LE(rate*2,28)
  wav.writeUInt16LE(2,32)
  wav.writeUInt16LE(16,34)
  wav.write('data',36)
  wav.writeUInt32LE(count*2,40)
  for(let i=0;i<count;i++){
    let sample=0
    notes.forEach((freq,n)=>{
      const t=i/rate-beat*n
      if(t<0)return
      const phase=2*Math.PI*freq*t
      sample+=(Math.sin(phase)+.18*Math.sin(phase*2.01))*Math.min(1,t*80)*Math.exp(-3.5*t)
    })
    wav.writeInt16LE(Math.round(sample*14500*Math.min(1,(count-i)/500)),44+i*2)
  }
  return wav
}
writeFileSync(join(sounds,'chime.wav'),tone([523.25,659.25,784,1046.5,784],.36))
writeFileSync(join(sounds,'breeze.wav'),tone([392,493.88,587.33,739.99,587.33,493.88],.47))
console.log('Generated 2 landscapes, 2 patterns, 20 stickers and 2 tones.')
