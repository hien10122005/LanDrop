let group=[],dir='',lastAccess='',lastLibMode='',waiting=[]
const panel=$('toolPanel')
function recipient(){return $('to').value==='group'?group:$('to').value}
function pickGroup(others){
 const d=node(document.body,'dialog')
 node(d,'h2','Gửi cùng lúc')
 for(let x of others){
  let label=node(d,'label','','row line'),check=node(label,'input')
  check.type='checkbox';check.value=x.id;check.checked=group.includes(x.id)
  check.style.cssText='width:20px;margin:0'
  node(label,'span',x.name)
 }
 const ok=node(d,'button','Chọn thiết bị','primary wide')
 ok.onclick=()=>{
  group=Array.from(d.querySelectorAll(':checked'),b=>b.value)
  if(!group.length)return
  $('to').querySelector('[value=group]')?.remove()
  $('to').add(new Option(others.filter(x=>group.includes(x.id)).map(x=>x.name).join(', '),'group',true,true))
  chosen=true;hint();d.close()
 }
 d.onclose=()=>d.remove();d.showModal()
}
function feedback(e){$('feedback').textContent=e.message||e}
let page='transfer'
const navigation=[...document.querySelectorAll('#rail [data-page]')]
function menu(open){
 document.body.classList.toggle('menuOpen',open)
 $('scrim').hidden=!open
 $('toolsBtn').setAttribute('aria-expanded',String(open))
 if(open)$('dismiss').focus()
}
function leaveRoom(){
 page='transfer'
 menu(false)
 document.body.classList.remove('online')
 $('rail').hidden=panel.hidden=$('pageTitle').hidden=true
}
function navigate(id){
 menu(false)
 if(!state)return
 page=id
 $('room').hidden=id!=='transfer'
 panel.hidden=id==='transfer'
 $('feedback').textContent=''
 for(let button of navigation){
  if(button.dataset.page===id){
   button.setAttribute('aria-current','page')
   $('pageTitle').textContent=button.firstChild.nextSibling?.textContent?.trim()||button.textContent.trim()
  }else button.removeAttribute('aria-current')
 }
 for(let pane of document.querySelectorAll('.toolPage'))pane.hidden=pane.id!==id
 updateTools()
 if(id==='clipboard')showClips()
 if(id==='library')browse()
 window.scrollTo(0,0)
}
navigation.forEach(button=>button.onclick=()=>navigate(button.dataset.page))
$('toolsBtn').onclick=()=>menu(true)
$('dismiss').onclick=$('scrim').onclick=()=>{menu(false);$('toolsBtn').focus()}
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&document.body.classList.contains('menuOpen'))$('dismiss').click()})
$('prefs').onclick=()=>{menu(false);$('settings').click()}
$('hideTools').onclick=()=>navigate('transfer')
$('check').onclick=()=>navigate('net')
function updateTools(){
 document.body.classList.add('online')
 $('toolsBtn').hidden=$('pageTitle').hidden=$('rail').hidden=false
 document.querySelector('[data-page=net]').hidden=!state.pin
 $('myName').textContent=state.name
 $('role').textContent=(state.pin?'Máy chủ · ':'Máy khách · ')+(state.version||'3.4')
 $('avatar').textContent=state.name.slice(0,1).toUpperCase()
 $('clipTarget').textContent=$('to').selectedOptions[0]?.text||'thiết bị đang chọn'
 $('fromExplorer').hidden=!state.queued?.length
 if(state.queued?.length){
  $('fileNames').textContent=state.queued.map(f=>f.name).join(', ')
  $('confirmShare').textContent='Gửi đến '+($('to').selectedOptions[0]?.text||'…')
 }
 if(panel.hidden)return
 if(page==='library'&&lastLibMode!==state.library){lastLibMode=state.library;browse()}
 const host=!!state.pin
 $('openShared').hidden=$('backupOpen').hidden=!host
 if(!host)return
 $('integrate').textContent=state.sendTo?'Gỡ LanDrop khỏi Send to':'Thêm LanDrop vào chuột phải → Send to' 
 $('diagBox').textContent=(state.addresses.length?'':'Chưa thấy mạng LAN. Kết nối Wi-Fi hoặc cắm dây mạng.\n')+'Địa chỉ hiện tại '+state.url+'\n'+state.last+'\nCòn trống '+size(state.free)+' trên PC.\nNếu quét không được, mở địa chỉ trên trong Safari hoặc Chrome. Hai máy cần cùng mạng và không dùng Wi-Fi khách. Kiểm tra tường lửa cho phép LanDrop trên mạng riêng. Nếu IP đã đổi, quét mã mới.'
 const signature=JSON.stringify(state.access)
 if(lastAccess===signature)return
 lastAccess=signature
 const box=$('rights');box.replaceChildren()
 node(box,'p','Chỉ thư mục '+state.shared+' có thể cấp quyền. Quyền này hết khi thoát phiên. Android ghép đôi bằng QR có thể được ghi nhớ qua các lần mở lại.')
 for(let x of state.access){
  let row=node(box,'div','','line')
  node(row,'b',x.name+(x.secure?' · TLS':' · HTTP'))
  let actions=node(row,'div','','row')
  let select=node(actions,'select')
  select.setAttribute('aria-label','Quyền thư mục của '+x.name)
  for(let [id,label] of [['off','Không chia sẻ'],['read','Chỉ đọc'],['write','Đọc và tải lên']])select.add(new Option(label,id))
  select.value=x.mode
  async function rights(change){
   try{await api('rights',{id:x.id,...change});feedback('Đã cập nhật quyền.');refresh()}
   catch(e){feedback(e);lastAccess=''}
  }
  select.onchange=()=>rights({mode:select.value})
  if(x.secure){
   node(actions,'button',x.trusted?'Quên máy':'Ghi nhớ máy').onclick=()=>{if(confirm((x.trusted?'Ngắt kết nối và quên ':'Cho phép tự kết nối ở các lần sau cho ')+x.name+'?'))rights({trust:!x.trusted})}
  }
 }
}
function showClips(){
 let box=$('clips');box.replaceChildren()
 for(let i of state.items.filter(x=>x.text)){
  let row=node(box,'div','','row line')
  node(row,'div',i.text,'entry')
  let m=i.text.match(/https?:\/\/[^\s<>"']+/)
  if(m){let lnk=node(row,'a','Mở link');lnk.href=m[0];lnk.target='_blank';lnk.rel='noopener noreferrer'}
  let b=node(row,'button','Sao chép')
  b.onclick=async()=>{try{await navigator.clipboard.writeText(i.text);feedback('Đã sao chép')}catch{prompt('Sao chép nội dung',i.text)}}
 }
}
$('clipRead').onclick=async()=>{try{$('clip').value=await navigator.clipboard.readText()}catch{$('clip').focus();feedback('Trình duyệt chưa cho phép đọc. Dán trực tiếp vào ô bên dưới.')}}
$('clipSend').onclick=async()=>{
 const text=$('clip').value.trim()
 if(!text||!recipient())return feedback('Chọn người nhận và nhập nội dung.')
 try{await api('text',{text,to:recipient()});$('clip').value='';navigate('transfer');done()}catch(e){feedback(e)}
}
async function browse(){
 lastLibMode=state?.library||''
 let box=$('libRows');box.replaceChildren()
 let mode=state.pin?'write':state.library
 $('libHint').textContent=mode==='off'?'Chưa được cấp quyền. Trên PC, mở Kiểm tra kết nối và cấp quyền cho thiết bị này.':'Chia sẻ / '+dir
 $('libZip').hidden=mode==='off';$('libUp').hidden=!dir;$('libPut').hidden=mode!=='write'
 if(mode==='off')return
 try{
  const results=await api('browse',{dir})
  box.replaceChildren()
  if(!results.length)node(box,'p','Thư mục trống.')
  for(let f of results){
   let row=node(box,'div','','row')
   if(f.dir){
    let enter=node(row,'button',f.name,'openDir')
    icon(enter,'folder')
    enter.onclick=()=>{dir=f.rel;browse()}
    const download=node(row,'button','Tải cả thư mục','downloadFolder')
    icon(download,'down')
    download.onclick=()=>downloadZip({directory:f.rel})
   }else{
    node(row,'div',f.name+' · '+size(f.size),'entry')
    if(/\.(png|jpe?g|webp|mp4|mp3|webm|pdf|mov)$/i.test(f.name)){
     let view=node(row,'a','Xem');view.href=f.url;view.target='_blank';view.rel='noopener'
    }
    let a=node(row,'a','Tải');a.href=f.url+'?download=1';a.download=f.name
   }
  }
 }catch(e){feedback(e)}
}
$('libZip').onclick=()=>downloadZip({directory:dir})
$('libRefresh').onclick=browse
$('libUp').onclick=()=>{dir=dir.split('/').slice(0,-1).join('/');browse()}
$('openShared').onclick=()=>api('open',{type:'shared'}).catch(feedback)
$('backupOpen').onclick=()=>api('open',{type:'backup'}).catch(feedback)
for(let [button,input,mode] of [['libPut','sharedFiles','shared'],['backupPick','photos','backup']]){
 $(button).onclick=()=>$(input).click()
 $(input).onchange=e=>{navigate('transfer');capture(e.target,mode)}
}
for(let k of ['workers','limit']){
 if(localStorage[k])$(k).value=localStorage[k]
 $(k).onchange=()=>{localStorage[k]=$(k).value;pump()}
}
const current=new Set()
let batches=[],remaining=0
function capture(input,mode){
 const next=input.cloneNode()
 next.onchange=input.onchange
 input.replaceWith(next)
 enqueue(input.files,mode)
}
function discardBatch(batch){
 batches=batches.filter(b=>b.batch!==batch)
 remaining=batches.reduce((n,b)=>n+b.files.length-b.index,0)
 waiting=waiting.filter(j=>{
  if(j.batch!==batch)return true
  j.box.remove();return false
 })
 for(const j of current)if(j.batch===batch)stopJob(j)
 pump()
}
const TYPE_COL={pdf:'#E11D48',png:'#0D9488',jpg:'#0D9488',jpeg:'#0D9488',webp:'#0D9488',gif:'#0D9488',mp4:'#2563EB',webm:'#2563EB',mov:'#2563EB',zip:'#D97706',rar:'#D97706','7z':'#D97706',doc:'#1D4ED8',docx:'#1D4ED8',txt:'#475569',md:'#475569'}
function queueSummary(){
 const jobs=[...current].filter(j=>!j.canceled)
 const paused=jobs.filter(j=>j.paused).length
 const total=jobs.length+waiting.length+remaining
 $('badge').textContent=total;$('badge').hidden=total===0
 if($('queuePanel')){$('queuePanel').hidden=total===0;$('queuePanel').classList.toggle('is-on',total>0)}
 $('queueBar').hidden=total===0
 $('queueTotal').textContent='Còn '+total+' file'
 $('queueInfo').textContent=[(jobs.length-paused)+' đang gửi',paused&&paused+' tạm dừng',(waiting.length+remaining)+' chờ'].filter(Boolean).join(' · ')
 updateQueueRing()
}
function updateQueueRing(){
 if(!$('queueRing'))return
 const all=[...current,...waiting].filter(j=>!j.canceled)
 let tot=0,sent=0
 for(const j of all){tot+=Math.max(1,j.f.size);sent+=Math.min(j.f.size,j.sent||0)}
 for(const b of batches)for(let k=b.index;k<b.files.length;k++)tot+=Math.max(1,b.files[k].size)
 const p=tot?Math.min(1,sent/tot):0
 $('queueRing').style.setProperty('--p',p.toFixed(3))
 $('queuePanel')?.classList.toggle('is-done',totalDone(all,p))
}
function totalDone(all,p){return !all.length&&!batches.length&&p>=1}
$('queueFold')?.addEventListener('click',()=>{
 const pan=$('queuePanel');if(!pan)return
 const fold=!pan.classList.contains('is-fold')
 pan.classList.toggle('is-fold',fold)
 $('queueFold').setAttribute('aria-expanded',String(!fold))
})
function stopJob(job){
 job.canceled=true
 job.controller.abort()
 job.box.remove()
}
$('cancelAll').onclick=()=>{
 const activeJobs=[...current].filter(j=>!j.canceled)
 const count=activeJobs.length+waiting.length+remaining
 if(!count||!confirm('Hủy gửi '+count+' file trong cửa sổ này? File đã gửi xong vẫn được giữ lại.'))return
 batches=[];remaining=0
 for(const job of waiting.splice(0))job.box.remove()
 for(const job of activeJobs)stopJob(job)
 queueSummary()
 notice('Đã dừng hàng đợi gửi file.')
}
function pump(){
 // Create only the jobs visible in the queue. FileList stays lazy.
 while(batches.length && waiting.length+current.size<8){
  const b=batches[0],f=b.files[b.index++]
  remaining--
  if(b.index===b.files.length)batches.shift()
  const ext=(f.name.split('.').pop()||'').toLowerCase()
  const box=node($('uploads'),'div','','u075-f')
  const ic=node(box,'span',ext.slice(0,4).toUpperCase()||'FILE','u075-ic')
  ic.setAttribute('aria-hidden','true');ic.style.setProperty('--c',TYPE_COL[ext]||'#0F766E')
  const fx=node(box,'div','','u075-fx')
  node(fx,'b',f.name+' → '+b.label)
  const rel=droppedPaths.get(f)||f.webkitRelativePath||''
  const folder=b.mode==='shared'?b.dir:rel.split('/').slice(0,-1).join('/')
  const job={f,to:b.to,box,fx,mode:b.mode,folder,batch:b.batch,expected:b.files.length,canceled:false,paused:false,sent:0}
  node(fx,'button','Hủy chờ').onclick=()=>{waiting.splice(waiting.indexOf(job),1);box.remove();pump()}
  waiting.push(job)
 }
 while(current.size<Math.min(4,Math.max(1,+$('workers').value||1))&&waiting.length){
  const job=waiting.shift()
  current.add(job)
  job.fx.querySelector('button')?.remove()
  upload(job).catch(error).finally(()=>{job.worker?.terminate();job.box.remove();current.delete(job);pump()})
 }
 queueSummary()
}
function enqueue(files,mode='send'){
 const to=mode==='send'?recipient():'host'
 if(!to)return notice('Chọn thiết bị nhận trước khi gửi.')
 const label=mode==='send'?$('to').selectedOptions[0].text:mode==='backup'?'Sao lưu':'Thư mục chung'
 const batch=Array.from(crypto.getRandomValues(new Uint32Array(4))).join('-')
 if(!files.length)return
 if(!current.size){tab="outbox";$("search").value="";render()}
 batches.push({files,index:0,to,mode,label,batch,dir})
 remaining+=files.length
 pump()
}
const sleep=n=>new Promise(r=>setTimeout(r,n))
async function upload(job){
 const {f,to,box,fx,mode,folder}=job
 const controller=job.controller=new AbortController()
 let id,retries=0
 const bar=node(fx,'progress','','srOnly'),track=node(fx,'span','','u075-bar'),fillBar=node(track,'i')
 bar.max=f.size||1;bar.value=0;bar.setAttribute('value','0')
 const row=node(fx,'div','','row wrap'),label=node(row,'small','Đang gửi'),pause=node(row,'button','Tạm dừng','push'),cancel=node(row,'button','Hủy')
 track.setAttribute('aria-hidden','true')
 pause.onclick=()=>{job.paused=!job.paused;pause.textContent=job.paused?'Tiếp tục':'Tạm dừng';queueSummary()}
 cancel.onclick=()=>{stopJob(job);queueSummary()}
 const resumeKey='part:'+sha256(JSON.stringify([f.name,f.size,f.lastModified,folder,mode]))
 while(!job.canceled){
  if(job.paused){await sleep(200);continue}
  try{
   if(!id){
    const resume=localStorage.getItem(resumeKey)||''
    id=await api('start',{name:f.name,size:f.size,to,folder,mode,batch:job.batch,expected:job.expected,verify:true,resume})
    job.fresh=!resume
    if(f.size>4194304)localStorage.setItem(resumeKey,id)
   }
   if(job.canceled)break
   let offset=job.fresh?0:await api('offset?id='+id),start=performance.now(),initial=offset
   job.fresh=false
   const hash=sha256.create()
   if(f.size>=1048576&&!job.worker)job.worker=new Worker('/hash.js')
   let reset=true
   async function digest(bytes,final){
    if(!job.worker){hash.update(bytes);return {bytes,hex:final?hash.hex():''}}
    return new Promise((resolve,reject)=>{
     job.worker.onmessage=e=>resolve(e.data)
     job.worker.onerror=()=>{job.worker.terminate();job.worker=null;reject(new Error('Lỗi kiểm tra file'))}
     job.worker.postMessage({bytes,reset,final},[bytes])
     reset=false
    })
   }
   if(offset.complete){localStorage.removeItem(resumeKey);box.remove();done();return}
   if(offset)label.textContent='Đang kiểm tra phần đã gửi…'
   for(let i=0;i<offset&&!job.canceled;i+=4194304)await digest(await f.slice(i,Math.min(i+4194304,offset)).arrayBuffer())
   do{
    if(job.canceled||job.paused)break
    let bytes=await f.slice(offset,offset+4194304).arrayBuffer()
    if(job.canceled)break
    const result=await digest(bytes,offset+bytes.byteLength===f.size)
    if(job.canceled)break
    bytes=result.bytes
    let headers=result.hex?{'X-SHA256':result.hex}:{}
    const request=new AbortController()
    const abort=()=>request.abort()
    controller.signal.addEventListener('abort',abort,{once:true})
    const timeout=setTimeout(abort,300000)
    try{
     offset=await api('chunk?id='+id+'&offset='+offset,bytes,true,headers,request.signal)
    }finally{
     clearTimeout(timeout)
     controller.signal.removeEventListener('abort',abort)
    }
    retries=0;bar.value=offset;job.sent=offset;track.style.setProperty('--p',(offset/(f.size||1)).toFixed(3));updateQueueRing()
    let elapsed=performance.now()-start,speed=(offset-initial)*1000/(elapsed||1),limit=Math.max(0,+$('limit').value)
    label.textContent=Math.floor(offset/(f.size||1)*100)+'% · '+size(speed)+'/s · '+Math.ceil((f.size-offset)/(speed||1))+'s'
    if(offset===f.size){localStorage.removeItem(resumeKey);box.remove();done();if(job.expected===1)notice('Đã xử lý '+f.name);return}
    if(limit)for(let t=(offset-initial)*1000/(limit*1048576)-elapsed;t>0&&!job.canceled&&!job.paused;t-=200)await sleep(Math.min(t,200))
   }while(offset<f.size)
  }catch(e){
   if(job.canceled)break
   if(!e.status&&retries++<3){label.textContent='Mất kết nối · đang thử lại';await sleep(1000*retries);continue}
   if(e.status===410){discardBatch(job.batch);break}
   if(e.status===404||e.status===422)localStorage.removeItem(resumeKey)
   if(e.status===404)id=null
   label.textContent=e.message;job.paused=true;pause.textContent='Thử lại';queueSummary()}
 }
 localStorage.removeItem(resumeKey)
 if(id)await api('cancel?id='+id).catch(e=>{
  if(e.status!==404)error('Đã dừng gửi. Không thể xác nhận xóa phần file dở trên máy chủ.')
 })
 box.remove()
}


$('integrate').onclick=async()=>{
 try{const on=await api('integrate',{on:!state.sendTo});feedback(on?'Đã thêm vào Send to. Nhấp phải file, chọn Hiển thị thêm tùy chọn → Send to → LanDrop 3.':'Đã gỡ lối tắt.');refresh()}catch(e){feedback(e)}
}
for(const id of ['confirmShare','skipShare'])$(id).onclick=async()=>{
 const send=id==='confirmShare'
 if(send&&!recipient())return notice('Chọn thiết bị nhận.')
 $('confirmShare').disabled=$('skipShare').disabled=true
 try{
  await api('explorer',{tokens:state.queued.map(x=>x.token),send,to:send?recipient():'host'})
  if(send)done();else refresh()
 }catch(e){error(e)}
 finally{$('confirmShare').disabled=$('skipShare').disabled=false}
}
