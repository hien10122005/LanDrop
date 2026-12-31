const $=id=>document.getElementById(id)
const icons={
 menu:'M3 6h18M3 12h18M3 18h18',close:'M5 5l14 14M19 5 5 19',back:'M20 12H4m7-7-7 7 7 7',
 swap:'M3 7h17l-5-5M21 17H4l5 5',
 clip:'M9 4H5v17h14V4h-4M9 2h6v5H9ZM9 12h6m-6 4h4',
 cloud:'M7 18a5 5 0 0 1-1-10 7 7 0 0 1 13 2 4 4 0 0 1-1 8M12 21V10m-4 4 4-4 4 4',
 devices:'M12 16H2V4h17v3M7 20h5m-3-4v4M15 10h7v11h-7ZM18 18h1',
 speed:'M3 18a10 10 0 1 1 18 0H3ZM12 15l5-6M6 12l1 1M12 7v1',

 folder:'M2 6a2 2 0 0 1 2-2h6l2 3h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2ZM2 10h20',
 up:'M12 16V3m-5 5 5-5 5 5M3 15v5h18v-5',
 down:'M12 3v13m-5-5 5 5 5-5M3 16v5h18v-5',
 text:'M3 4h18v13H9l-6 4ZM7 9h10M7 13h6',
 copy:'M8 8h13v13H8ZM15 5V3H3v12h2',
 settings:'M3 7h3m4 0h11M3 17h11m4 0h3M6 5h4v4H6ZM14 15h4v4h-4Z',
 inbox:'M2 13 6 4h12l4 9v7H2ZM2 13h6l2 3h4l2-3h6',
 eye:'M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7ZM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6Z',
 moon:'M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8Z',
 sun:'M12 3v2M12 19v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M3 12h2M19 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8Z'
}
function icon(n,k){n.insertAdjacentHTML('afterbegin','<svg aria-hidden="true" viewBox="0 0 24 24"><path d="'+icons[k]+'"/></svg>')}
document.querySelectorAll('[data-icon]').forEach(n=>icon(n,n.dataset.icon))
const hasInviteHash=location.hash.includes('.')
const fragment=location.hash.slice(1).split(".")[0]
history.replaceState(null,'','/')
let key=sessionStorage.keyLan||'', active=false, last='', devices='', busy=false, state, tab='inbox', zipIds=[], chosen=false
$('device').value=localStorage.lanName||/iPhone|iPad|Android|Windows|Mac/i.exec(navigator.userAgent)?.[0]||'Thiết bị'
function theme(d){
 document.body.classList.toggle('dark',d)
 localStorage.dark=d?'1':'0'
 if($('themeQuick'))$('themeQuick').setAttribute('aria-checked',String(d))
}
theme(localStorage.dark==='1')
$('theme').onclick=$('themeQuick').onclick=()=>theme(!document.body.classList.contains('dark'))
/* Lucian UX/UI Prompt #435 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#435 */
const toastCtrl=(()=>{
 const rg=$('toastRg'),rm=window.matchMedia('(prefers-reduced-motion: reduce)').matches
 const H=56,GAP=8,LIFE=3600,MAX=3
 let toasts=[],open=false,paused=false,leaveT=0
 function layout(){
  const live=toasts.filter(t=>!t.gone),n=live.length
  live.forEach((t,k)=>{
   const i=n-1-k,y=open?-i*(H+GAP):-i*10,s=open?1:1-i*0.055
   t.el.style.setProperty('--y',y+'px')
   t.el.style.setProperty('--s',s.toFixed(3))
   t.el.style.setProperty('--o',i<MAX?1:0)
   t.el.style.zIndex=String(20-i)
   t.el.classList.toggle('is-back',!open&&i>0)
  })
  rg.style.height=(open&&n>1?n*H+(n-1)*GAP:H+16)+'px'
 }
 function timer(t){clearTimeout(t.tm);t.t0=Date.now();if(!paused)t.tm=setTimeout(()=>{if(rg.isConnected)dismiss(t)},t.left)}
 function dismiss(t,dir,quiet){
  if(t.gone)return
  t.gone=true;clearTimeout(t.tm)
  const el=t.el;el.style.pointerEvents='none'
  const finish=()=>{el.remove();const idx=toasts.indexOf(t);if(idx>=0)toasts.splice(idx,1)}
  layout()
  if(rm||!el.animate){finish();return}
  const y=el.style.getPropertyValue('--y')||'0px',s=el.style.getPropertyValue('--s')||'1'
  if(dir){
   const v=Math.max(1.2,Math.abs(t.v||0)),dist=360,dur=Math.max(160,Math.min(300,dist/v))
   el.classList.add('is-drag')
   el.animate([{transform:`translate3d(${t.dx||0}px,${y},0) scale(${s})`,opacity:1},{transform:`translate3d(${dir*dist}px,${y},0) scale(${s}) rotate(${dir*6}deg)`,opacity:0}],{duration:dur,easing:'cubic-bezier(.2,.7,.3,1)',fill:'forwards'}).onfinish=finish
  }else{
   el.animate([{opacity:quiet?0:1},{transform:`translate3d(0,calc(${y} + 12px),0) scale(${s*0.94})`,opacity:0}],{duration:240,easing:'cubic-bezier(.4,0,.6,1)',fill:'forwards'}).onfinish=finish
  }
 }
 function swipe(t){
  const el=t.el;let on=false,x0=0,hist=[]
  el.addEventListener('pointerdown',e=>{if(e.button!==0||e.target.closest('button')||t.gone)return;on=true;x0=e.clientX;t.dx=0;t.v=0;hist=[[e.clientX,e.timeStamp]];el.classList.add('is-drag');try{el.setPointerCapture(e.pointerId)}catch{}})
  el.addEventListener('pointermove',e=>{if(!on)return;t.dx=e.clientX-x0;hist.push([e.clientX,e.timeStamp]);if(hist.length>5)hist.shift();el.style.setProperty('--x',t.dx.toFixed(1)+'px');el.style.opacity=String(Math.max(0.35,1-Math.abs(t.dx)/280))})
  const end=()=>{if(!on)return;on=false;const a=hist[0],b=hist[hist.length-1];t.v=b&&a&&b[1]>a[1]?(b[0]-a[0])/(b[1]-a[1]):0;el.style.opacity='';if(Math.abs(t.dx)>75||Math.abs(t.v)>0.6){dismiss(t,(Math.abs(t.v)>0.6?t.v:t.dx)>0?1:-1);return}el.classList.remove('is-drag');el.style.setProperty('--x','0px');t.dx=0}
  el.addEventListener('pointerup',end);el.addEventListener('pointercancel',end)
 }
 function setOpen(v){if(open===v)return;open=v;paused=v;rg.classList.toggle('is-paused',v);toasts.forEach(t=>{if(t.gone)return;if(v){clearTimeout(t.tm);t.left=Math.max(500,t.left-(Date.now()-t.t0))}else timer(t)});layout()}
 rg.addEventListener('pointerenter',()=>{clearTimeout(leaveT);setOpen(true)})
 rg.addEventListener('pointerleave',()=>{clearTimeout(leaveT);leaveT=setTimeout(()=>{if(!rg.contains(document.activeElement))setOpen(false)},120)})
 rg.addEventListener('focusin',()=>setOpen(true))
 rg.addEventListener('focusout',e=>{if(!rg.contains(e.relatedTarget))setOpen(false)})
 rg.addEventListener('keydown',e=>{if(e.key!=='Escape')return;const el=e.target.closest('.u435-t'),t=toasts.find(x=>x.el===el);if(t&&!t.gone){e.preventDefault();dismiss(t)}})
 return msg=>{
  $('toast').textContent=msg
  if(!msg)return
  const el=document.createElement('div');el.className='u435-t is-in'
  el.innerHTML='<span class="u435-ic" aria-hidden="true"><span class="ok"><svg viewBox="0 0 24 24"><path d="m6 12.5 4 4 8-9"/></svg></span></span><span class="u435-tx"></span><button type="button" class="u435-x" aria-label="Đóng thông báo"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18"/></svg></button><span class="u435-pb" aria-hidden="true"><i style="animation-duration:'+LIFE+'ms"></i></span>'
  el.querySelector('.u435-tx').textContent=msg
  const t={el,left:LIFE}
  el.querySelector('.u435-x').addEventListener('click',()=>dismiss(t))
  swipe(t);toasts.push(t)
  if(!rm){el.style.setProperty('--y','60px');el.style.setProperty('--s','.9');el.style.setProperty('--o','0');el.style.transition='none';rg.appendChild(el);void el.offsetWidth;el.style.transition=''}
  else rg.appendChild(el)
  timer(t)
  const live=toasts.filter(x=>!x.gone)
  if(live.length>MAX)dismiss(live[0],0,true)
  layout()
 }
})()
function notice(msg){toastCtrl(msg)}
function error(e){$('err').textContent=e.message||e}
async function api(path,data={},raw=false,extra={},signal){
 let r=await fetch('/'+path,{method:'POST',headers:{'X-Lan':key||'pairing',...extra},body:raw?data:JSON.stringify(data),signal:signal||AbortSignal.timeout?.(raw||path==='explorer'||path==='zip'?300000:15000)})
 if(!r.ok)throw Object.assign(new Error(({404:'Thiếu file trên máy chủ. Hãy kiểm tra thư mục nhận.',401:'Mã sai hoặc phiên đã hết hạn. Hãy quét lại QR hoặc nhập PIN mới.',403:'Máy chủ chưa cấp quyền hoặc đã thu hồi quyền.',422:'File không khớp. Thử lại từ đầu.',409:'Kiểm tra lại thiết bị nhận hoặc file đang gửi.',429:'Thử lại sau 1 phút.',500:'Kiểm tra quyền ghi trên máy chủ.',507:'Máy chủ không đủ chỗ trống.'})[r.status]||'Không thể thực hiện. Kiểm tra kết nối.'),{status:r.status})
 return (path==='qr'||path==='androidqr')?r.blob():r.json()
}
function node(parent,tag,txt='',cls=''){
 let n=document.createElement(tag);n.textContent=txt;n.className=cls;parent.append(n);return n
}
function size(n){let i=Math.min(4,Math.floor(Math.log2(n||1)/10));return +(n/1024**i).toFixed(2)+' '+['B','KB','MB','GB','TB'][i]}
function showLogin(keepPin=false){state=null;last='';devices='';tab='inbox';active=false;$('toolsBtn').hidden=true;leaveRoom();$('login').hidden=false;$('room').hidden=true;$('status').textContent='Chưa kết nối';$('status').classList.add('bad');$('settings').hidden=true;if(!keepPin)pinCtrl?.reset?.()}
/* Lucian UX/UI Prompt #406 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#406 */
const pinCtrl=(()=>{
 const box=$('pinBox'),native=$('pin'),row=$('pinRow'),live=$('pinLive')
 if(!box||!native||!row)return null
 const rm=window.matchMedia('(prefers-reduced-motion: reduce)').matches
 let vals=['','','','','',''],busyPin=false,bs=[],ins=[],gs=[]
 for(let k=0;k<6;k++){
  const b=document.createElement('div')
  b.className='u406-b';b.style.setProperty('--i',k);b.style.setProperty('--mx',((2.5-k)*50)+'px');b.style.setProperty('--d',Math.abs(2.5-k)*2)
  b.innerHTML='<input class="u406-in" type="text" inputmode="numeric" pattern="[0-9]*" maxlength="6" autocomplete="'+(k?'off':'one-time-code')+'"><span class="u406-g" aria-hidden="true"></span>'
  b.querySelector('input').setAttribute('aria-label','Số thứ '+(k+1)+' của mã PIN')
  row.appendChild(b);bs.push(b);ins.push(b.querySelector('input'));gs.push(b.querySelector('.u406-g'))
 }
 function syncNative(){native.value=vals.join('')}
 function renderBoxes(popAt){
  ins.forEach((d,j)=>{
   d.value=vals[j];bs[j].classList.toggle('is-fill',!!vals[j])
   if(gs[j].textContent!==vals[j]){
    gs[j].textContent=vals[j]
    if(vals[j]&&popAt&&popAt.includes(j)){gs[j].classList.remove('is-pop');void gs[j].offsetWidth;gs[j].classList.add('is-pop')}
   }
  })
  syncNative()
 }
 function cur(j){bs.forEach((b,n)=>b.classList.toggle('is-cur',n===j));if(j>=0&&ins[j])ins[j].focus({preventScroll:true})}
 function fill(i,text){
  const ds=String(text||'').replace(/\D/g,'').split('')
  if(ds.length>=6)i=0
  const changed=[]
  if(!ds.length&&i===0&&text===''){vals=['','','','','',''];renderBoxes();return}
  ds.forEach((c,j)=>{if(i+j<6){vals[i+j]=c;changed.push(i+j)}})
  row.classList.remove('is-err');renderBoxes(changed)
  const next=vals.indexOf('')
  if(next>=0)cur(Math.max(next,Math.min(5,i+ds.length)))
 }
 native.addEventListener('input',()=>{const v=native.value.replace(/\D/g,'').slice(0,6);vals=['','','','','',''];v.split('').forEach((c,i)=>vals[i]=c);renderBoxes()})
 $('pinLabel')?.addEventListener('click',e=>{e.preventDefault();cur(Math.max(0,vals.indexOf('')))})
 ins.forEach((d,i)=>{
  d.addEventListener('focus',()=>bs.forEach((b,n)=>b.classList.toggle('is-cur',n===i)))
  d.addEventListener('blur',()=>bs[i].classList.remove('is-cur'))
  d.addEventListener('pointerdown',()=>{if(!busyPin)bs.forEach((b,n)=>b.classList.toggle('is-cur',n===i))})
  d.addEventListener('input',()=>{
   if(busyPin){renderBoxes();return}
   const v=d.value.replace(/\D/g,''),old=vals[i]
   if(!v){vals[i]='';renderBoxes();return}
   let add=v;if(old&&v.length>1)add=v.indexOf(old)===0?v.slice(old.length):v.slice(0,v.length-old.length)||v
   fill(i,add)
  })
  d.addEventListener('paste',e=>{const t=e.clipboardData?.getData('text');if(!t)return;e.preventDefault();if(!busyPin)fill(i,t)})
  d.addEventListener('keydown',e=>{
   if(busyPin)return
   if(e.key==='Backspace'){e.preventDefault();if(vals[i]){vals[i]='';renderBoxes();cur(i)}else if(i>0){vals[i-1]='';renderBoxes();cur(i-1)}}
   else if(e.key==='ArrowLeft'&&i>0){e.preventDefault();cur(i-1)}
   else if(e.key==='ArrowRight'&&i<5){e.preventDefault();cur(i+1)}
   else if(e.key==='Enter')$('login').requestSubmit()
  })
 })
 return{
  busy:v=>{busyPin=v;row.classList.toggle('is-busy',v);if(v)row.classList.remove('is-err','is-merge')},
  ok:()=>{row.classList.remove('is-busy','is-err');row.classList.add('is-merge');live.textContent='Đã xác thực';return new Promise(r=>setTimeout(r,rm?0:320))},
  fail:()=>{row.classList.remove('is-busy');row.classList.add('is-err');live.textContent='Mã PIN chưa khớp';row.classList.remove('is-shake');void row.offsetWidth;row.classList.add('is-shake');setTimeout(()=>{if(!$('login').hidden&&row.classList.contains('is-err')){vals=['','','','','',''];renderBoxes();row.classList.remove('is-err');cur(0)}},rm?200:680)},
  reset:()=>{busyPin=false;vals=['','','','','',''];row.classList.remove('is-busy','is-err','is-merge','is-shake');renderBoxes()}
 }
})()
async function join(code,manual=false){
 try{
  if(manual)pinCtrl?.busy(true)
  key=await api('pair',{code,name:$('device').value})
  $('err').textContent=''
  if(manual&&pinCtrl)await pinCtrl.ok()
  await connect()
 }catch(e){showLogin(manual);error(e);if(manual)pinCtrl?.fail()}
 finally{pinCtrl?.busy(false)}
}
$('login').onsubmit=e=>{e.preventDefault();join($('pin').value,true)}
async function connect(){sessionStorage.keyLan=key;active=true;await refresh()}
function hint(){
 $('confirmShare').textContent='Gửi đến '+($('to').selectedOptions[0]?.text||'…')
 document.querySelectorAll('#quick [data-id]').forEach(b=>b.setAttribute('aria-pressed',b.dataset.id===$('to').value))
 if(!$('to').value){$('heading').textContent='Chọn nơi nhận';$('hint').textContent='Thiết bị trước đã ngắt kết nối.';return}
 const shared=$('to').value==='all'
 $('heading').textContent=shared?'Chia sẻ cho cả phòng':'Gửi file'
 $('hint').textContent=shared?'Thiết bị vào sau cũng có thể tải. Chọn file để gửi ngay.':($('to').value==='host'?'File sẽ tự lưu vào thư mục nhận trên máy tính.':'Chọn hoặc kéo file vào đây để gửi ngay. Máy chủ lưu một bản.')
}
$('to').onchange=()=>{chosen=true;hint()}
function showDevices(s){
 let d=JSON.stringify([s.devices,s.peers,s.me])
 if(d===devices)return
 devices=d
 let to=$('to'),prev=to.value,others=s.devices.filter(x=>x.id!==s.me)
 to.replaceChildren()
 $('quick').replaceChildren()
 for(let x of others){
  let b=node($('quick'),'button',x.name)
  b.dataset.id=x.id
  b.title='Bấm để chọn, kéo file vào đây để gửi'
  b.onclick=()=>{to.value=x.id;chosen=true;hint()}
  b.ondragover=e=>{e.preventDefault();b.classList.add('primary')}
  b.ondragleave=()=>b.classList.remove('primary')
  b.ondrop=e=>{e.preventDefault();b.classList.remove('primary');b.click();handleDrop(e.dataTransfer)}
 }
 if(others.length>1){
  let m=node($('quick'),'button','Chọn nhiều','plain')
  m.onclick=()=>pickGroup(others)
 }
 $('devices').replaceChildren()
 for(let x of others){
  to.add(new Option(x.name+(x.id==='host'?' • Máy chủ':''),x.id))
  node($('devices'),'p',x.name,'dot')
 }
 if(!others.length)node($('devices'),'p','Chưa có thiết bị khác. Quét QR để kết nối.')
 to.add(new Option('Mọi thiết bị','all'))
 if(chosen&&[...to.options].some(x=>x.value===prev))to.value=prev
 else if(prev&&prev!=='all'&&!others.some(x=>x.id===prev)){
  to.add(new Option('Chọn lại thiết bị','',true,true));to.lastChild.disabled=true
  notice('Thiết bị vừa ngắt kết nối. Hãy chọn lại nơi nhận.')
 }else if(prev&&!chosen&&others.some(x=>x.id===prev))to.value=prev
 hint()
 $('peers').replaceChildren()
 for(let p of s.peers||[]){let a=node($('peers'),'a','Kết nối máy '+p.slice(7));a.href=p;a.target='_blank';a.rel='noopener'}
}
async function refresh(){
 if(!active||busy)return
 busy=true
 try{
 const search=$('search').value.trim().toLowerCase()
 const s=await api('state',{compact:true,search,rev:state?.search===search?state.rev:undefined})
 if($('search').value.trim().toLowerCase()!==search){setTimeout(refresh,0);return}
 s.search=search
 if(s.items===null)s.items=state?.items||[]
 $('status').textContent=s.pin&&s.devices.length===1?'Sẵn sàng':'Đã kết nối';$('status').classList.remove('bad')
 $('login').hidden=true;$('room').hidden=page!=='transfer';$('settings').hidden=false
 $('room').classList.toggle('guest',!s.pin)
 $('identity').textContent=s.pin?('Máy chủ · '+s.name):('Máy này · '+s.name)
 if(s.pin&&($('pair').hidden||$('code').textContent!==s.pin||$('url').textContent!==s.url)){
 $('apkQR').removeAttribute('src');if($('qr').src)URL.revokeObjectURL($('qr').src)
 $('qr').src=URL.createObjectURL(await api('qr'));$('code').textContent=s.pin;$('url').textContent=s.url;$('pair').hidden=$('folder').hidden=$('admin').hidden=false
 }
 showDevices(s)
 const fresh=s.items[0]
 if(state&&!search&&!state.search&&fresh&&fresh.at>(state.items[0]?.at||0)&&fresh.source!==s.me){
   notice('Đã nhận từ '+fresh.sender)
   if(!$('search').value)tab='inbox'
 }
 state=s
 updateTools()
 let signature=s.rev+'|'+search
 if(last!==signature){last=signature;render();if(page==='clipboard')showClips()}
 }catch(e){$('status').textContent='Mất kết nối';$('status').classList.add('bad');if(e.status===401){showLogin();error(e)}}
 finally{busy=false}
}
let copyTipT=0
function copyText(txt,b){
 let ok=false
 try{let t=node(document.body,'textarea');t.style.position='fixed';t.style.top='0';t.value=txt;t.select();ok=document.execCommand('copy');t.remove()}catch{}
 b.focus({preventScroll:true})
 if(b.id==='copy'&&$('copyCard')){
  const card=$('copyCard'),tip=card.querySelector('.u008-tip')
  clearTimeout(copyTipT);card.classList.remove('is-copied');void card.offsetWidth;card.classList.add('is-copied')
  if(tip)tip.textContent='Đã sao chép'
  copyTipT=setTimeout(()=>{card.classList.remove('is-copied');if(tip)tip.textContent=''},1800)
 }
 if(ok)notice('Đã sao chép');else prompt('Sao chép nội dung',txt)
}
async function downloadZip(payload){
 if(document.getElementById('packing'))return
 const packing=node(document.body,'div','Đang tạo ZIP trên máy chủ…','')
 packing.id='packing'
 packing.setAttribute('role','status')
 try{
  const href=await api('zip',payload)
  const link=node(document.body,'a')
  link.href=href;link.download='';link.hidden=true;link.click();link.remove()
  notice('ZIP đã sẵn sàng. Liên kết tải có hiệu lực 30 phút.')
 }catch(e){notice(e.message)}finally{packing.remove()}
}
const expanded=new Set(),pages=new Map()
let zipGroups=[],searchTimer
function removeButton(row,item,folder=false){
 if(item.mode!=='send'||item.source!==state.me)return
 const title=folder?item.folder.split('/')[0]:item.name
 const btn=node(row,'button','Xóa','retract')
 btn.title='Thu hồi '+title
 btn.onclick=async()=>{
  if(!confirm('Xóa '+(folder?'cả thư mục ':'')+'“'+title+'” khỏi phiên gửi? '+(folder?'Các file đang gửi trong thư mục này cũng sẽ dừng. ':'')+'Liên kết tải sẽ hết hiệu lực. Các bản đã lưu trên máy vẫn còn.'))return
  btn.disabled=true
  try{
   const count=await api('revoke',folder?{folderId:item.folderId}:{id:item.id})
   if(folder){discardBatch(item.batch);expanded.delete(item.folderId);pages.delete(item.folderId)}
   notice('Đã thu hồi '+count+' file')
   await refresh()
  }catch(e){btn.disabled=false;notice(e.message)}
 }
}
function folderRow(list,group,q){
 const item=group[0],key=item.folderId,title=item.folder.split('/')[0]
 const row=node(list,'div','','line row folderRow')
 const toggle=node(row,'button','','expandDir')
 icon(toggle,'folder')
 const info=node(toggle,'span')
 node(info,'b',title)
 const length=item.count||group.length
 const incomplete=item.expected>length
 const count=length+(incomplete?'/'+item.expected:'')
 const who=item.source===state.me?'Đến '+item.label:'Từ '+item.sender
 node(info,'small',count+' file · '+size(item.total??group.reduce((n,x)=>n+x.size,0))+' · '+who)
 const opened=expanded.has(key)||Boolean(q)
 node(info,'small',opened?'Thu gọn danh sách':'Xem từng file')
 toggle.setAttribute('aria-expanded',String(opened))
 const download=node(row,'button',incomplete?'Tải ZIP phần đã nhận':'Tải cả thư mục','downloadFolder')
 icon(download,'down')
 download.title='Tải '+title+'.zip'
 download.onclick=()=>downloadZip({folderId:key})
 removeButton(row,item,true)
 const contents=node(list,'div','','contents')
 contents.hidden=!opened
 const fill=async()=>{
  if(contents.childElementCount)return
  if(item.count){
   const start=Math.min(pages.get(key)||0,Math.floor((item.matched-1)/60)*60)
   const nav=node(contents,'div','','row spread')
   const go=n=>{pages.set(key,n);contents.replaceChildren();contents.scrollTop=0;fill()}
   node(nav,'button','Trước').onclick=()=>go(start-60)
   nav.firstChild.disabled=start===0
   node(nav,'small',(start+1)+'–'+Math.min(start+60,item.matched)+' / '+item.matched)
   node(nav,'button','Tiếp').onclick=()=>go(start+60)
   nav.lastChild.disabled=start+60>=item.matched
   try{
    const items=await api('children',{folderId:key,start,search:q})
    if(nav.parentNode===contents)for(const child of items)fileRow(contents,child)
   }catch(e){notice(e.message)}
   return
  }
  for(const child of group)if(!q||[child.folder,child.name,child.sender,child.label].join(' ').toLowerCase().includes(q))fileRow(contents,child)
 }
 if(opened)fill()
 toggle.onclick=()=>{
  contents.hidden=!contents.hidden
  if(contents.hidden)expanded.delete(key);else{expanded.add(key);fill()}
  toggle.setAttribute('aria-expanded',String(!contents.hidden))
  info.lastChild.textContent=contents.hidden?'Xem từng file':'Thu gọn danh sách'
 }
}
/* Lucian UX/UI Prompt #416 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#416 */
const tabList=$('historyTabs'),tabThumb=$('tabThumb'),tabButtons=[$('inbox'),$('outbox'),$('all')]
let prevTabIdx=0,tabSlideDir=0
function positionTabThumb(animate=true){
 const idx=tabButtons.findIndex(b=>b.id===tab)
 const b=tabButtons[idx>=0?idx:0]
 if(!tabList||!tabThumb||!b||!b.offsetWidth)return
 const dir=idx>=prevTabIdx?1:-1
 if(!animate)tabThumb.style.transition='none'
 else{
  tabThumb.style.setProperty('--tl',dir>0?'.58s':'.36s')
  tabThumb.style.setProperty('--tr',dir>0?'.36s':'.58s')
 }
 tabThumb.style.setProperty('--l',b.offsetLeft+'px')
 tabThumb.style.setProperty('--r',(tabList.clientWidth-b.offsetLeft-b.offsetWidth)+'px')
 if(!animate){void tabThumb.offsetWidth;tabThumb.style.transition=''}
}
if(typeof ResizeObserver!=='undefined'&&tabList)new ResizeObserver(()=>positionTabThumb(false)).observe(tabList)
tabList?.addEventListener('keydown',e=>{
 const cur=tabButtons.findIndex(b=>b.id===tab)
 const next=e.key==='ArrowRight'?cur+1:e.key==='ArrowLeft'?cur-1:e.key==='Home'?0:e.key==='End'?tabButtons.length-1:null
 if(next===null)return
 e.preventDefault()
 const btn=tabButtons[(next+tabButtons.length)%tabButtons.length]
 btn.click();btn.focus({preventScroll:true})
})
function render(){
 const list=$('items'),q=$('search').value.toLocaleLowerCase().trim()
 list.replaceChildren()
 let rows=state.items.filter(i=>tab==='all'||(tab==='outbox')===(i.source===state.me))
 for(const b of tabButtons){const on=b.id===tab;b.setAttribute('aria-selected',String(on));b.tabIndex=on?0:-1}
 $('inbox').textContent='Đã nhận ('+state.items.reduce((n,i)=>n+(i.source!==state.me?(i.count||1):0),0)+')'
 $('outbox').textContent='Đã gửi ('+state.items.reduce((n,i)=>n+(i.source===state.me?(i.count||1):0),0)+')'
 requestAnimationFrame(()=>positionTabThumb(tabSlideDir!==0))
 $('tools').hidden=!rows.length&&!q
 const folders=new Map()
 for(const row of rows)if(row.folderId){
  if(!folders.has(row.folderId))folders.set(row.folderId,[])
  folders.get(row.folderId).push(row)
 }
 rows=rows.filter(i=>i.count||[i.folder,i.name,i.text,i.sender,i.label].join(' ').toLocaleLowerCase().includes(q))
 zipGroups=rows.filter(i=>i.count).map(i=>i.folderId)
 zipIds=rows.filter(i=>i.id&&!i.count).map(i=>i.id)
 const total=zipIds.length+rows.reduce((n,i)=>n+(i.matched||0),0)
 $('zip').textContent=q?'Tải kết quả ZIP':'Tải tất cả ZIP'
 $('zip').hidden=!total||(!q&&total===1)||(!q&&folders.size===1&&rows.every(x=>x.folderId));$('zip').title='Tải '+total+' file đang hiển thị'
 if(!rows.length){
  /* Lucian UX/UI Prompt #440 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#440 */
  const empty=node(list,'div','','empty u440')
  empty.innerHTML='<svg class="u440-il" viewBox="0 0 160 120" aria-hidden="true"><ellipse class="sh" cx="80" cy="116" rx="50" ry="5"/><path class="sp" d="M138 22l1.8 4.4 4.4 1.8-4.4 1.8-1.8 4.4-1.8-4.4-4.4-1.8 4.4-1.8z"/><path class="sp" d="M20 40l1.4 3.4 3.4 1.4-3.4 1.4-1.4 3.4-1.4-3.4-3.4-1.4 3.4-1.4z"/><path class="sp" d="M128 70l1 2.5 2.5 1-2.5 1-1 2.5-1-2.5-2.5-1 2.5-1z"/><g class="fol"><path class="bk" d="M28 34a8 8 0 0 1 8-8h22a6 6 0 0 1 4.6 2.2l4.6 5.8H124a8 8 0 0 1 8 8v58a8 8 0 0 1-8 8H36a8 8 0 0 1-8-8z"/><path class="fr" d="M22 56a8 8 0 0 1 8-8h100a8 8 0 0 1 8 8.6l-4.4 44a8 8 0 0 1-8 7.4H34.4a8 8 0 0 1-8-7.4z"/><path class="fh" d="M30 48h100a8 8 0 0 1 8 8.6l-.3 3H22.1l-.1-3.6A8 8 0 0 1 30 48z"/></g></svg>'
  node(empty,'b',q?'Không tìm thấy kết quả':tab==='outbox'?'Bạn chưa gửi gì':'Chưa có nội dung')
  node(empty,'p',q?'Thử tìm với từ khóa khác.':tab==='outbox'?'Chọn file hoặc gửi văn bản ở trên.':'File và tin nhắn mới nhận sẽ hiện ở đây.')
  const go=node(empty,'button',q?'Xóa bộ lọc':'Chọn file gửi ngay','u440-go')
  go.type='button'
  icon(go,q?'close':'up')
  go.onclick=q?()=>{$('search').value='';render();if(state.search)refresh()}:()=>$('file').click()
 }
 const drawn=new Set()
 for(let item of rows){
  if(!item.folderId){fileRow(list,item);continue}
  if(!drawn.has(item.folderId)){
   drawn.add(item.folderId)
   folderRow(list,folders.get(item.folderId),q)
  }
 }
 if(tabSlideDir){
  list.style.setProperty('--d',String(tabSlideDir))
  list.classList.remove('is-slide');void list.offsetWidth;list.classList.add('is-slide')
  tabSlideDir=0
 }
}
const PREVIEW_RE=/\.(png|jpe?g|webp|gif|mp4|webm|mov|mp3|wav|ogg|m4a|pdf|txt|md|json|log|csv)$/i
function closePreview(){
 $('previewBody').replaceChildren()
 if($('previewDialog').open)$('previewDialog').close()
}
$('previewClose').onclick=$('previewCloseBottom').onclick=closePreview
$('previewDialog').onclose=()=>$('previewBody').replaceChildren()
async function openPreview(item){
 const body=$('previewBody'),inline='/get/'+item.id+'?inline=1',down='/get/'+item.id
 body.replaceChildren()
 $('previewTitle').textContent=item.folder+item.name
 $('previewDownload').href=down
 $('previewDownload').download=item.name
 const ext=item.name.split('.').pop().toLowerCase()
 if(['png','jpg','jpeg','webp','gif'].includes(ext)){
  const img=node(body,'img');img.src=inline;img.alt=item.name
 }else if(['mp4','webm','mov'].includes(ext)){
  const v=node(body,'video');v.src=inline;v.controls=true;v.playsInline=true
 }else if(['mp3','wav','ogg','m4a'].includes(ext)){
  const a=node(body,'audio');a.src=inline;a.controls=true
 }else if(ext==='pdf'){
  const f=node(body,'iframe');f.src=inline;f.title=item.name
 }else{
  const pre=node(body,'pre','Đang tải nội dung…')
  try{
   const res=await fetch(inline)
   const txt=await res.text()
   pre.textContent=txt.length>200000?txt.slice(0,200000)+'\n\n… (đã rút gọn hiển thị)':txt
  }catch{pre.textContent='Không đọc được nội dung xem trước.'}
 }
 $('previewDialog').showModal()
}
function fileRow(list,item){
  let row=node(list,'div','','line row')
  const badge=node(row,'span',item.id?(item.name.split('.').pop().slice(0,4).toUpperCase()||'FILE'):'TXT','filetype')
  if(!item.id)badge.dataset.kind='txt'
  else if(/\.(png|jpe?g|webp|gif)$/i.test(item.name))badge.dataset.kind='img'
  else if(/\.(mp4|webm|mov|mp3|wav|ogg|m4a)$/i.test(item.name))badge.dataset.kind='vid'
  let content=node(row,'div','','entry')
  node(content,item.id?'b':'div',item.id?item.folder+item.name:item.text)
  let who=item.source===state.me?'Đến '+item.label:'Từ '+item.sender+(item.to!==state.me&&item.to!=='all'?' → '+item.label:'')
  node(content,'small',(item.id?size(item.size)+' · ':'')+who+' · '+new Date(item.at*1000).toLocaleTimeString('vi-VN'))
  if(item.sha256){
   let h=node(content,'details','','hash')
   node(h,'summary','SHA-256'+(item.mode==='backup'?' · Sao lưu':item.mode==='shared'?' · Thư mục chung':''))
   node(h,'span',item.sha256)
  }
  if(item.id){
   if(PREVIEW_RE.test(item.name)){let pv=node(row,'button','Xem');pv.onclick=()=>openPreview(item)}
   let a=node(row,'a','Tải xuống');a.href='/get/'+item.id;a.download=item.name;removeButton(row,item)
  }else{
   let m=item.text.match(/https?:\/\/[^\s<>"']+/)
   if(m){let lnk=node(row,'a','Mở link');lnk.href=m[0];lnk.target='_blank';lnk.rel='noopener noreferrer'}
   let b=node(row,'button','Sao chép');b.onclick=()=>copyText(item.text,b)
  }
}
for(let id of ['inbox','outbox','all'])$(id).onclick=()=>{const nextIdx=tabButtons.findIndex(b=>b.id===id),curIdx=tabButtons.findIndex(b=>b.id===tab);prevTabIdx=curIdx>=0?curIdx:0;tabSlideDir=nextIdx===curIdx?0:(nextIdx>curIdx?1:-1);tab=id;$('search').value='';render();if(state.search)refresh()}
$('search').oninput=()=>{
 pages.clear()
 clearTimeout(searchTimer)
 if(!state.search&&!state.items.some(i=>i.count))render()
 else searchTimer=setTimeout(refresh,220)
}
$('zip').onclick=()=>downloadZip({ids:zipIds,groups:zipGroups,search:state.search})
$('settings').onclick=()=>{$('rename').value=state?.name||'';$('options').showModal()}
$('close').onclick=()=>$('options').close()
$('save').onclick=async()=>{let name=$('rename').value.trim();if(!name)return;try{localStorage.lanName=await api('rename',{name});$('options').close();refresh()}catch(e){alert(e.message)}}
$('reset').onclick=async()=>{if(confirm('Quên tất cả máy tin cậy, ngắt mọi thiết bị, đổi QR và PIN, xóa lịch sử trên màn hình? File đã lưu vẫn còn trên máy.')){await api('reset');location.reload()}}
$('quit').onclick=async()=>{if(confirm('Dừng truyền file và thoát LanDrop trên máy chủ?')){await api('quit');active=false;leaveRoom();$('options').close();$('room').hidden=$('settings').hidden=true;$('status').textContent='Đã thoát';error('LanDrop đã dừng. Bạn có thể đóng cửa sổ này.');window.close()}}
$('android').onclick=async()=>{
 try{
  if(!$('apkQR').src)$('apkQR').src=URL.createObjectURL(await api('androidqr'))
  $('apkUrl').textContent=state.url+'/LanDrop-Android.apk'
  $('apkPanel').showModal()
 }catch(e){error(e)}
}
$('back').onclick=()=>$('apkPanel').close()
$('copy').onclick=()=>copyText(state.url,$('copy'))
$('folder').title='Mở thư mục nhận'
$('folder').setAttribute('aria-label','Mở thư mục nhận')
$('folder').onclick=()=>api('folder').catch(error)
$('write').onclick=()=>{$('editor').hidden=!$('editor').hidden;$('msg').focus()}
let afterUpload
function done(){
 if(!remaining&&!waiting.length&&current.size<=1){
  tab='outbox';$('search').value=''
  clearTimeout(afterUpload)
  afterUpload=setTimeout(()=>{if(state){render();refresh()}},120)
 }
}
$('send').onclick=async()=>{
 if(!$('msg').value.trim()||!$('to').value)return notice('Nhập nội dung và chọn nơi nhận.')
 try{await api('text',{text:$('msg').value,to:recipient()});$('msg').value='';$('editor').hidden=true;done();notice('Đã gửi văn bản')}catch(e){error(e)}
}
$('pick').onclick=()=>$('file').click()
$('directory').onclick=()=>$('tree').click()
if(!('webkitdirectory' in $('tree'))||/iPhone|Android|iPad/.test(navigator.userAgent)){$('directory').hidden=true;$('write').style.gridColumn='1/-1'}
for(let id of ['file','tree'])$(id).onchange=e=>{capture(e.target)}
$('drop').ondragover=e=>{e.preventDefault();$('drop').classList.add('over')}
$('drop').ondragleave=()=>$('drop').classList.remove('over')
const droppedPaths=new WeakMap()
async function readAllEntries(reader){
 const out=[]
 for(;;){
  const batch=await new Promise((res,rej)=>reader.readEntries(res,rej))
  if(!batch.length)break
  out.push(...batch)
 }
 return out
}
async function collectEntry(entry,prefix,out){
 if(entry.isFile){
  const f=await new Promise((res,rej)=>entry.file(res,rej))
  if(prefix)droppedPaths.set(f,prefix+f.name)
  out.push(f)
 }else if(entry.isDirectory){
  const next=prefix+entry.name+'/'
  for(const child of await readAllEntries(entry.createReader()))await collectEntry(child,next,out)
 }
}
async function handleDrop(dt){
 const items=[...(dt.items||[])]
 const entries=items.map(i=>i.webkitGetAsEntry?.()).filter(Boolean)
 if(!entries.some(e=>e.isDirectory))return enqueue(Array.from(dt.files))
 const rootFiles=[]
 let total=0
 for(const e of entries){
  if(e.isDirectory){
   const dirFiles=[]
   await collectEntry(e,'',dirFiles)
   if(dirFiles.length){total+=dirFiles.length;enqueue(dirFiles)}
  }else if(e.isFile){
   const f=await new Promise((res,rej)=>e.file(res,rej))
   rootFiles.push(f)
  }
 }
 if(rootFiles.length){total+=rootFiles.length;enqueue(rootFiles)}
 if(!total)notice('Thư mục thả vào không có file nào.')
}
$('drop').ondrop=e=>{e.preventDefault();$('drop').classList.remove('over');handleDrop(e.dataTransfer)}
document.addEventListener('paste',e=>{if(page==='transfer'&&state&&active&&e.clipboardData.files.length&&!document.querySelector('dialog[open]')&&!['INPUT','TEXTAREA'].includes(e.target.tagName)){e.preventDefault();enqueue(Array.from(e.clipboardData.files))}})
$('settings').hidden=true
if(fragment&&location.hostname==='127.0.0.1'&&!hasInviteHash){document.body.classList.add('online');key=fragment;connect()}else if(fragment){document.body.classList.add('online');join(fragment)}else if(key){document.body.classList.add('online');connect()}else queueMicrotask(showLogin)
setInterval(refresh,1200)

