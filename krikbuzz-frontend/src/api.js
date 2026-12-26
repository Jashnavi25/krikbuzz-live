export const API=(import.meta.env.VITE_API_URL||'').replace(/\/$/,'');
export function wsUrl(since){
 const origin=(import.meta.env.VITE_WS_URL|| (API?API.replace(/^http/,'ws')+'/ws':location.origin.replace(/^http/,'ws')+'/ws'));
 return origin+'?matchId=demo&since='+since;
}
export async function request(path, {method='GET',body,token}={}){
 const r=await fetch(API+'/api'+path,{method,headers:{...(body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},...(body?{body:JSON.stringify(body)}:{})});
 const data=await r.json().catch(()=>({}));
 if(!r.ok)throw Error(data.error||data.message||('Request failed ('+r.status+')'));
 return data;
}
