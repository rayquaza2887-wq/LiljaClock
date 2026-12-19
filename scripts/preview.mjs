import {createServer} from 'node:http'
import {readFile, readFileSync} from 'node:fs'
import {fileURLToPath} from 'node:url'
import {extname} from 'node:path'
import {execFileSync} from 'node:child_process'

const root=fileURLToPath(new URL('..',import.meta.url))
process.chdir(root)
execFileSync(process.execPath,['scripts/assets.mjs','preview'],{stdio:'inherit'})
const mime={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8',
  '.css':'text/css; charset=utf-8','.json':'application/json','.png':'image/png','.wav':'audio/wav'}
const generated='build/preview/'
const assets=generated+'assets/'
const files=new Map([['/','preview/index.html'],['/ui.css','preview/ui.css'],
  ['/clock.js','preview/clock.js'],['/catalog.json',assets+'catalog.json'],
  ['/calendar.json',assets+'calendar.json'],['/chime.wav',generated+'res/raw/chime.wav'],
  ['/breeze.wav',generated+'res/raw/breeze.wav']])
const catalog=JSON.parse(readFileSync(assets+'catalog.json','utf8'))
for(const item of Object.values(catalog).flat())files.set('/'+item.id,assets+item.id)
const server=createServer((req,res)=>{
  const path=files.get(req.url.split('?')[0])
  if(!path || !['GET','HEAD'].includes(req.method)){res.writeHead(404);return res.end()}
  readFile(path,(err,data)=>{
    if(err){res.writeHead(404);return res.end()}
    res.writeHead(200,{'Content-Type':mime[extname(path)],'Content-Length':data.length,
      'Cache-Control':'no-store','X-Content-Type-Options':'nosniff',
      'Content-Security-Policy':"default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; media-src 'self' blob:; frame-ancestors 'none'"})
    res.end(req.method==='HEAD'?undefined:data)
  })
})
server.listen(Number(process.env.LILJA_PORT||4184),'127.0.0.1',()=>{
  console.log('http://127.0.0.1:'+server.address().port)
})
