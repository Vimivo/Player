// Run with Node.js 20+ and a local Chrome (override CHROME on other platforms).
import {readFileSync,writeFileSync,existsSync,mkdtempSync,rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import {fileURLToPath,pathToFileURL} from 'node:url'
import {execFileSync} from 'node:child_process'
process.chdir(fileURLToPath(new URL('.',import.meta.url)))
const inputs={logo:'../../brand/vimivo-icon-foreground-source.png',music:'music.png',video:'video.png',gestures:'gestures.png',speed:'speed.png'}
const images={}
execFileSync("ffmpeg",["-loglevel","error","-y","-i","../../brand/vimivo-play-store-icon.png","-frames:v","1","-threads","1","-pix_fmt","rgba","-update","1","../play/icon.png"])
for(const [key,file] of Object.entries(inputs)){
 if(existsSync(file))images[key]='data:image/png;base64,'+readFileSync(file).toString('base64')
}
const work=mkdtempSync(join(tmpdir(),'vimivo-art-'))
try{
 const file=join(work,'index.html')
 writeFileSync(file,readFileSync('art.html','utf8').replace('const sources = null','const sources = '+JSON.stringify(images)))
 const chrome=process.env.CHROME||'/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
 const result=execFileSync(chrome,['--headless','--disable-gpu','--no-first-run','--disable-background-networking','--user-data-dir='+work,'--virtual-time-budget=10000','--dump-dom',pathToFileURL(file).href],{maxBuffer:64000000,encoding:'utf8',timeout:90000})
 const files=[...result.matchAll(/<output id="((?:windows|play)\/[a-z0-9-]+)">([A-Za-z0-9+/=]+)<\/output>/g)]
 if(files.length!==Object.keys(images).length+3)throw Error('Incomplete render')
 for(const [,path,bytes] of files){
  execFileSync('ffmpeg',['-loglevel','error','-y','-f','image2pipe','-i','pipe:0','-frames:v','1','-threads','1','-pix_fmt','rgb24','-update','1','../'+path+'.png'],{input:Buffer.from(bytes,'base64')})
 }
 console.log(files.length+' assets rendered')
}finally{rmSync(work,{recursive:true,force:true,maxRetries:3})}
