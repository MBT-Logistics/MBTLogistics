/* Added to every page by the app: files the bilty "downloads" (PDF, Excel, backup) are saved in
   Downloads / MBT Bilty and offered for sharing; Print uses Android printing (printer or Save as PDF). */
(function(){
 if(window.__mbtApp||!window.MBTApp)return;window.__mbtApp=1;
 const send=async(href,name)=>{try{const b=await (await fetch(href)).blob();const fr=new FileReader();
   fr.onload=()=>{const s=String(fr.result),i=s.indexOf(',');MBTApp.saveFile(name||'file',b.type||'',s.slice(i+1))};fr.readAsDataURL(b)}
  catch(e){alert('Could not save the file: '+e)}};
 const grab=a=>{const h=a.href||'';if(a.hasAttribute('download')&&(h.startsWith('blob:')||h.startsWith('data:'))){send(h,a.getAttribute('download')||a.download);return true}return false};
 const C=HTMLAnchorElement.prototype.click;HTMLAnchorElement.prototype.click=function(){if(grab(this))return;return C.call(this)};
 const D=EventTarget.prototype.dispatchEvent;EventTarget.prototype.dispatchEvent=function(e){if(this instanceof HTMLAnchorElement&&e&&e.type==='click'&&grab(this))return true;return D.call(this,e)};
 document.addEventListener('click',e=>{const a=e.target&&e.target.closest&&e.target.closest('a[download]');if(a&&grab(a))e.preventDefault()},true);
 window.print=function(){try{window.dispatchEvent(new Event('beforeprint'))}catch(e){}MBTApp.print(document.title||'Bilty')};
})();
