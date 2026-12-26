import assert from 'node:assert/strict';
const base=(process.env.BASE_URL||'http://localhost:8080').replace(/\/$/,'');
const wsBase=(process.env.WS_URL||base.replace(/^http/,'ws')+'/ws');
const count=Number(process.env.CLIENTS||50);
const snapshot=await fetch(base+'/api/matches').then(r=>r.json());
const since=snapshot[0].seq;
const start=Date.now();
const slots=Array.from({length:count},(_,i)=>({i,seen:new Map(),last:since}));
const sockets=slots.map(slot=>{
 const s=new WebSocket(wsBase+'?matchId=demo&since='+since);
 s.addEventListener('message',e=>{
  const m=JSON.parse(e.data);if(m.type!=='ball'||m.seq<=since)return;
  assert.equal(m.seq,slot.last+1,'non-contiguous sequence on client '+slot.i);
  slot.last=m.seq;slot.seen.set(m.seq,Date.now());
 });return s;
});
try{
 await new Promise((resolve,reject)=>{
  const timer=setTimeout(()=>reject(new Error('Connection timeout')),10000);
  Promise.all(sockets.map(s=>new Promise((ok,no)=>{if(s.readyState===1)ok();else{s.addEventListener('open',ok,{once:true});s.addEventListener('error',no,{once:true})}}))).then(()=>{clearTimeout(timer);resolve()},reject)
 });
 await new Promise(r=>setTimeout(r,12500));
 const common=[...slots[0].seen.keys()].filter(seq=>slots.every(s=>s.seen.has(seq)));
 assert.ok(common.length>=2,'Not enough deliveries reached every client');
 let maxSkew=0;
 const stored=await fetch(base+'/api/matches/demo/balls?since='+since).then(r=>r.json());
 const bySeq=new Map(stored.balls.map(b=>[b.seq,b]));
 let maxLatency=0;
 for(const seq of common){
  const times=slots.map(s=>s.seen.get(seq));
  maxSkew=Math.max(maxSkew,Math.max(...times)-Math.min(...times));
  if(bySeq.has(seq)&&Date.parse(bySeq.get(seq).timestamp)>start+1000)
   maxLatency=Math.max(maxLatency,Math.max(...times)-Date.parse(bySeq.get(seq).timestamp));
 }
 console.log({clients:count,commonDeliveries:common.length,maxFanoutSkewMs:maxSkew,maxServerTimestampToClientMs:maxLatency});
 assert.ok(maxSkew<=1000,'Client fanout exceeded 1 second');
 if(maxLatency>1000)console.warn('Timestamp-to-client exceeded 1s; check clock sync, backlog, hosting latency');
 const previous=slots[0].last;
 sockets[0].close();
 await new Promise(r=>setTimeout(r,7000));
 const expected=await fetch(base+'/api/matches/demo/balls?since='+previous).then(r=>r.json());
 assert.ok(expected.balls.length>=1);
 const recovered=[];
 await new Promise((resolve,reject)=>{
  const s=new WebSocket(wsBase+'?matchId=demo&since='+previous);
  const timer=setTimeout(()=>{s.close();reject(Error('Replay timeout'))},8000);
  s.addEventListener('message',event=>{const m=JSON.parse(event.data);if(m.type==='ball'){recovered.push(m.seq);if(recovered.length>=expected.balls.length){clearTimeout(timer);s.close();resolve()}}});
 });
 assert.deepEqual(recovered,expected.balls.map(b=>b.seq));
 console.log('PASS: ordered reconnect replay',recovered);
}finally{sockets.forEach(s=>s.close())}
