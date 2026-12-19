// Deterministic RGBA illustrations, independent of any files on the builder's machine.
import {crc32, deflateSync} from 'node:zlib'

function chunk(name, data) {
  const result = Buffer.alloc(12 + data.length)
  result.writeUInt32BE(data.length, 0)
  result.write(name, 4, 4, 'ascii')
  data.copy(result, 8)
  result.writeUInt32BE(crc32(result.subarray(4, result.length - 4)), result.length - 4)
  return result
}

function png(width, height, paint) {
  const header = Buffer.alloc(13)
  header.writeUInt32BE(width, 0)
  header.writeUInt32BE(height, 4)
  header[8] = 8
  header[9] = 6
  const stride = width * 4 + 1
  const rows = Buffer.alloc(stride * height)
  for (let row = 0; row < height; row++) {
    for (let col = 0; col < width; col++) {
      const [r,g,b,a=255] = paint(col/width, row/height)
      const i = row * stride + 1 + col * 4
      rows[i] = r
      rows[i+1] = g
      rows[i+2] = b
      rows[i+3] = a
    }
  }
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'), chunk('IHDR',header),
    chunk('IDAT',deflateSync(rows)),chunk('IEND',Buffer.alloc(0))])
}

const mix = (a,b,t) => a.map((v,i) => v+(b[i]-v)*Math.min(1,Math.max(0,t)))
const white = [255,255,255]
const ink = [49,56,89]
const palette = [[255,206,90],[255,158,174],[127,214,222],[180,173,248],[255,171,123]]

export function sticker(i) {
  const sleepy = [5,7,12].includes(i)
  return png(128,128,(u,v)=>{
    const x=u-.5, y=v-.5
    const d=Math.hypot(x,y)
    const ray=Math.cos(9*Math.atan2(x,y)+i*.45)
    const radius=.398+.06*ray
    if (d>radius+.024) return [0,0,0,0]
    if (d>radius) return white
    if (d>.30) return palette[i%5]
    const eye=Math.abs(x)-.112
    const wink=sleepy || (i%3===0 && x>0)
    if (Math.abs(eye)<.05 && (wink
      ? Math.abs(y+.015-(sleepy ? .027 : -.027)*Math.cos(eye*33))<.014
      : (eye/.026)**2+((y+.02)/.046)**2<1)) return ink
    if (Math.hypot((Math.abs(x)-.18)*.65,y-.06)<.035) return [255,155,163]
    if (i===18 || sleepy) {
      if (Math.hypot(x,y-.10)<.036) return ink
    } else if (Math.abs(x)<.061 && Math.abs(y-.10+8*x*x)<.013) return ink
    return [255,249,222]
  })
}

export function pattern(blue) {
  const shade=blue?[226,245,255]:[255,232,241]
  return png(384,384,(x,y)=>{
    const u=x*4%1-.5,v=y*4%1-.5
    const even=(Math.floor(x*4)+Math.floor(y*4))%2===0
    return (even ? u*u+v*v<.23 : Math.abs(u)+Math.abs(v)<.49) ? shade : white
  })
}

export function landscape(night) {
  const top=night?[75,83,158]:[136,204,247]
  const edge=night?[252,176,181]:[255,226,201]
  const hills=night?[[165,132,190],[111,104,175],[73,74,138]]
                    :[[124,190,202],[90,159,184],[60,122,161]]
  // A sun or crescent, a string of stars, drifting clouds and three ridgelines.
  const stars=Array.from({length:32},(_,j)=>[(j*.618+.21)%1,(j*.311)% .5,.004+.003*(j%4)])
  return png(1000,800,(x,y)=>{
    let color=mix(top,edge,y/.66)
    const d=Math.hypot(x-.68,(y-.35)*.8)
    color=mix(color,white,.3*Math.exp(-d*d*20))
    if(d<.104 && (!night || Math.hypot(x-.72,(y-.30)*.8)>.092))
      color=night?[255,247,209]:[255,253,224]
    if(y<.52 && d>.145){
      for(const [a,b,s] of stars){
        const u=Math.abs(x-a),v=Math.abs(y-b)
        if (u+v<s && u*v<s*s*.08) return white
      }
    }
    for(const [a,b,r] of [[.38,.39,.10],[.86,.5,.083],[.12,.27,.068]]){
      const u=(x-a)/r,v=(y-b)/r
      if (v<.05 && (u*u+v*v<.52 || (Math.abs(u)-.64)**2+v*v<.19))
        color=mix(color,white,.48)
    }
    for(let k=0;k<3;k++){
      const ridge=.60+k*.127+.063*Math.sin(x*(6+k)+k*2)+.032*Math.cos(15*x-k)
      if(y>ridge)color=mix(hills[k],edge,(y-ridge)*.42)
    }
    return color
  })
}
