import React,{useState,useEffect,useRef} from 'react';
import {request,wsUrl} from './api.js';
const path='/matches/demo';
const buckets=['0-5','6-10','11+'];
function readSession(){try{return JSON.parse(sessionStorage.getItem('krikbuzz-session'))||null}catch{return null}}
export default function App(){
 const [session,setSession]=useState(readSession);
 const [match,setMatch]=useState(null),[balls,setBalls]=useState([]),[ranks,setRanks]=useState([]),[chat,setChat]=useState([]);
 const [status,setStatus]=useState('Connecting'),[error,setError]=useState('');
 const [mode,setMode]=useState('login'),[name,setName]=useState(''),[email,setEmail]=useState(''),[password,setPassword]=useState('');
 const [chatText,setChatText]=useState(''),[question,setQuestion]=useState(''),[answer,setAnswer]=useState('');
 const [notice,setNotice]=useState(''),[busy,setBusy]=useState(''),[showAuth,setShowAuth]=useState(false);
 const [tab,setTab]=useState('feed');
 const last=useRef(0);
 const mergeBalls=(incoming)=>setBalls(prev=>{const bySeq=new Map(prev.map(b=>[b.seq,b]));incoming.forEach(b=>bySeq.set(b.seq,{...bySeq.get(b.seq),...b}));return [...bySeq.values()].sort((a,b)=>b.seq-a.seq).slice(0,100)});
 const refresh=()=>request('/matches').then(data=>setMatch(old=>(old?.seq??0)>data[0].seq?old:data[0]));
 const refreshRanks=()=>request(path+'/leaderboard').then(setRanks);
 const refreshChat=()=>request(path+'/chat').then(c=>setChat(prev=>{const entries=new Map([...c,...prev].map(m=>[m.id,m]));return [...entries.values()].sort((a,b)=>a.id-b.id).slice(-60)}));
 useEffect(()=>{
  let socket,timer,cancelled=false,backoff=500;
  // Get a bounded recent scorecard first, then replay every event after that exact sequence.
  async function start(){
   try{
    const result=await request(path+'/recent');
    if(cancelled)return;
    mergeBalls(result.balls);
    last.current=result.balls.at(-1)?.seq||0;
    await Promise.all([refresh(),refreshRanks(),refreshChat()]);
    if(!cancelled)connect();
   }catch(e){if(!cancelled){setStatus('Offline');setError(e.message);timer=setTimeout(start,1500)}}
  }
  function connect(){
   if(cancelled)return;
   setStatus('Connecting');
   socket=new WebSocket(wsUrl(last.current));
   socket.onopen=()=>{setStatus('Live');setError('');backoff=500;refreshChat().catch(()=>{});refreshRanks().catch(()=>{})};
   socket.onmessage=e=>{
    if(cancelled)return;
    try{
     const m=JSON.parse(e.data);
     if(m.type==='ball'){
      if(m.seq<=last.current)return;
      if(m.seq!==last.current+1){socket.close();return}
      last.current=m.seq;mergeBalls([m]);setMatch(old=>({...old,...m,id:'demo',runs:m.score,lastBall:m}));
      refresh().catch(()=>{});
     }else if(m.type==='commentary')setBalls(prev=>prev.map(b=>b.seq===m.seq?{...b,commentary:m.commentary,commentarySource:m.commentarySource}:b));
     else if(m.type==='chat')setChat(prev=>[...prev.filter(c=>c.id!==m.id),m].slice(-60));
     else if(m.type==='leaderboard')setRanks(m.leaderboard);
    }catch{setError('Invalid live event; reconnecting');socket.close()}
   };
   socket.onerror=()=>socket.close();
   socket.onclose=()=>{if(!cancelled){setStatus('Reconnecting');timer=setTimeout(connect,backoff);backoff=Math.min(backoff*2,5000)}};
  }
  start();
  return()=>{cancelled=true;clearTimeout(timer);socket?.close()};
 },[]);
 async function perform(key,fn){setBusy(key);setNotice('');try{await fn()}catch(e){setNotice(e.message)}finally{setBusy('')}}
 function signIn(e){e.preventDefault();perform('auth',async()=>{const result=await request('/auth/'+mode,{method:'POST',body:{email,password,...(mode==='signup'?{name}:{})}});setSession(result);sessionStorage.setItem('krikbuzz-session',JSON.stringify(result));setPassword('');setShowAuth(false);setNotice('Signed in as '+result.user.name)})}
 function signOut(){setSession(null);sessionStorage.removeItem('krikbuzz-session');setNotice('Signed out')}
 function needSession(){if(!session){setShowAuth(true);setNotice('Sign in to join the action.');return false}return true}
 function predict(bucket){if(!needSession()||!match?.nextPrediction)return;perform('predict',async()=>{await request(path+'/predictions',{method:'POST',token:session.token,body:{...match.nextPrediction,bucket}});setNotice('Prediction accepted: '+bucket);await refreshRanks()})}
 function send(e){e.preventDefault();if(!needSession())return;perform('chat',async()=>{await request(path+'/chat',{method:'POST',token:session.token,body:{text:chatText}});setChatText('')})}
 function ask(e){e.preventDefault();perform('ask',async()=>{const result=await request(path+'/ask',{method:'POST',body:{question}});setAnswer(result.answer)})}
 const score=match?.score??0, wickets=match?.wickets??0;
 const team=match?.battingTeam||'India';
 return <>
  <header className="top"><div className="brand"><span className="logo">K</span><div>Krikbuzz<span className="brand-accent"> Live</span><small>Match centre</small></div></div><div className="top-actions"><span className={'connection '+(status==='Live'?'online':'')}>{status}</span>{session?<button onClick={signOut}>Sign out</button>:<button onClick={()=>setShowAuth(!showAuth)}>Sign in</button>}</div></header>
  <main>
   <div className="page-heading"><div><div className="eyebrow">T20 · SIMULATED DEMO</div><h1>India vs Australia</h1></div><span className="match-live"><i/> {status==='Live'?'LIVE':'DEMO'}</span></div>
   {error&&<div className="alert" role="alert">{error}. Retrying automatically.</div>}
   {showAuth&&<section className="panel auth"><h2>{mode==='login'?'Welcome back':'Join the match'}</h2><form onSubmit={signIn}>{mode==='signup'&&<label>Name<input value={name} onChange={e=>setName(e.target.value)} required maxLength={80}/></label>}<label>Email<input type="email" value={email} onChange={e=>setEmail(e.target.value)} required/></label><label>Password<input type="password" value={password} onChange={e=>setPassword(e.target.value)} minLength={8} required/></label><button disabled={busy==='auth'}>{busy==='auth'?'Please wait…':mode==='login'?'Sign in':'Create account'}</button><button type="button" className="secondary" onClick={()=>setMode(mode==='login'?'signup':'login')}>{mode==='login'?'Create an account':'Already registered?'}</button></form></section>}
   {notice&&<div className="alert" role="status">{notice}<button className="secondary" onClick={()=>setNotice('')} aria-label="Dismiss notice">×</button></div>}
   <section className="score-card" aria-label="Live scoreboard">
    <div className="score-head"><span>INNINGS {match?.innings??1}</span><span>{status}</span></div>
    <div className="score-main"><div><p className="team"><span className="flag">{team==='India'?'🇮🇳':'🇦🇺'}</span> {team.toUpperCase()}</p><div className="big-score">{match?score+'/'+wickets:'—'}</div><div className="muted">{match?.overs??'—'} overs · {match?.legalBalls??0} legal balls</div></div><div className="rate"><span>Run rate</span><strong>{match?Number(match.runRate||0).toFixed(2):'—'}</strong></div></div>
    <div className="score-foot"><span>Recent deliveries</span><div className="chips">{balls.filter(b=>b.innings===match?.innings&&b.outcome).slice(0,6).reverse().map(b=><span key={b.seq} className={'chip '+(b.wicket?'wicket':b.runs>=4?'boundary':'')}>{b.wicket?'W':!b.legal?'Wd':b.runs}</span>)}</div></div>
   </section>
   <nav className="tabs" aria-label="Match sections">{[['feed','Live feed'],['predict','Predictions'],['chat','Fan chat'],['ask','Ask the match']].map(([key,label])=><button key={key} className={tab===key?'active':''} onClick={()=>setTab(key)}>{label}</button>)}</nav>
   <div className="layout">
    <div className={'column '+(tab==='feed'?'mobile-active':'')}><section className="panel"><div className="panel-head"><h2>Ball-by-ball</h2><span className="tiny">Latest first</span></div>{balls.filter(b=>b.outcome).length===0?<p className="muted">Waiting for the next delivery…</p>:<div className="feed">{balls.filter(b=>b.outcome).map(b=><article key={b.seq} className="delivery"><div className="ball-time"><strong>{b.over}.{b.ball}</strong><small>#{b.seq}</small></div><span className={'chip '+(b.wicket?'wicket':b.runs>=4?'boundary':'')}>{b.wicket?'W':!b.legal?'Wd':b.runs}</span><div><strong>{b.outcome} · {b.batter}</strong><p>{b.commentary||'Commentary pending…'}</p>{b.commentarySource&&<span className="tiny">{b.commentarySource==='ai'?'AI commentary':'Data commentary'}</span>}</div></article>)}</div>}</section></div>
    <div className={'column '+(tab==='predict'?'mobile-active':'')}><section className="panel"><h2>Predict the next over</h2><p className="muted">Innings {match?.nextPrediction?.innings??'—'} · Over {match?.nextPrediction?.over??'—'}</p><div className="bucket-grid">{buckets.map(b=><button key={b} onClick={()=>predict(b)} disabled={!match?.nextPrediction||busy==='predict'}>{b}<small>runs</small></button>)}</div><p className="tiny">Correct: +10 · Adjacent: +3 · Locks at first delivery</p></section><section className="panel"><h2>Leaderboard</h2>{ranks.length===0?<p className="muted">Be the first to make a prediction.</p>:ranks.map((r,i)=><div key={r.userId} className="rank"><span>{i+1}</span><strong>{r.name}</strong><b>{r.points} pts</b></div>)}</section></div>
    <div className={'column '+(tab==='chat'?'mobile-active':'')}><section className="panel"><h2>Fan chat</h2><div className="chat-window" aria-label="Recent messages">{chat.length===0?<p className="muted">Start the conversation.</p>:chat.map(c=><div className="message" key={c.id}><strong>{c.name}</strong><p>{c.text}</p></div>)}</div><form className="inline-form" onSubmit={send}><input aria-label="Chat message" placeholder="Share your thoughts" value={chatText} onChange={e=>setChatText(e.target.value)} required maxLength={500}/><button disabled={busy==='chat'}>Send</button></form><p className="tiny">AI moderated · 5 messages / 10 seconds</p></section></div>
    <div className={'column '+(tab==='ask'?'mobile-active':'')}><section className="panel ai-panel"><h2>✧ Ask the match</h2><p className="muted">Answers grounded in the current stored scorecard.</p><div className="suggestions">{['Who is the top scorer?','What is the current run rate?','What is the score?'].map(q=><button className="secondary" key={q} onClick={()=>setQuestion(q)}>{q}</button>)}</div><form className="inline-form" onSubmit={ask}><input aria-label="Question about the match" placeholder="Ask a question..." value={question} onChange={e=>setQuestion(e.target.value)} required maxLength={500}/><button disabled={busy==='ask'}>{busy==='ask'?'…':'Ask'}</button></form>{answer&&<div className="answer" aria-live="polite">{answer}</div>}</section>{session?.user.role==='admin'&&<section className="panel"><h2>Admin controls</h2><button onClick={()=>perform('simulate',()=>request(path+'/simulate',{method:'POST',token:session.token}))}>Generate delivery</button></section>}</div>
   </div>
  </main><footer>Krikbuzz Live · India AI Open · Fictional, simulated match data</footer>
 </>
}
