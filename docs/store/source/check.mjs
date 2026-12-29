import {readFileSync, existsSync} from 'node:fs'
import {fileURLToPath} from 'node:url'
process.chdir(fileURLToPath(new URL('..',import.meta.url)))
let errors=0
function verify(ok,msg){if(!ok){console.error(msg);errors++}}
function check(path,w,h,{min=false,limit=50*1024*1024}={}){
 if(!existsSync(path)){verify(false,'Missing '+path);return}
 const data=readFileSync(path)
 const x=data.readUInt32BE(16), y=data.readUInt32BE(20)
 verify(data.subarray(0,8).toString('hex')==='89504e470d0a1a0a',path+' PNG signature')
 verify(min?(x>=w&&y>=h):(x===w&&y===h),path+' dimensions')
 verify(data.length<=limit,path+' size')
 if(path==="play/icon.png")verify(data[25]===6,"Expected RGBA Play icon")
 if(path.startsWith('play/')&&!path.endsWith('icon.png'))verify(data[25]===2,path+' must be opaque RGB')
 console.log(path,x,y,data.length)
}
check('play/icon.png',512,512,{limit:1024*1024})
check('play/feature.png',1024,500)
for (const name of ['01-music','02-video','03-gestures','04-speed'])check('play/'+name+'.png',1080,1920)
for(const locale of ['en','bn']){
 const [title,short,...body]=readFileSync('play/listing-'+locale+'.txt','utf8').split('\n\n')
 verify(title.length<=30&&short.length<=80&&body.join('\n\n').length<=4000,'Play text limits '+locale)
}
check('windows/tile.png',300,300)
check('windows/box.png',1080,1080)
check('windows/poster.png',1440,2160)
if(!process.argv.includes('--art-only')){
 const screens=['library','audio','video','queue','settings'].map(x=>'windows/screen-'+x+'.png').filter(existsSync)
 verify(screens.length>0,'Missing Windows capture')
 for(const screen of screens)check(screen,1366,768,{min:true})
}
process.exitCode=errors?1:0
