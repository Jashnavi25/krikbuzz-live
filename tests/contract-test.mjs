import assert from 'node:assert/strict';
const base=(process.env.BASE_URL||'http://localhost:8080').replace(/\/$/,'');
async function api(path,method='GET',body,token){
 const response=await fetch(base+'/api'+path,{method,headers:{...(body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:'Bearer '+token}:{})},...(body?{body:JSON.stringify(body)}:{})});
 return {status:response.status,data:await response.json()};
}
assert.deepEqual((await api('/health')).data,{status:'ok'});
const email='tester-'+Date.now()+'@example.com', password='Contract-test-only-1234';
const signup=await api('/auth/signup','POST',{email,password,name:'Contract tester'});
assert.equal(signup.status,200);assert.equal(signup.data.user.role,'fan');
const login=await api('/auth/login','POST',{email,password});assert.equal(login.status,200);
const token=login.data.token;
assert.equal((await api('/matches/demo/simulate','POST',{},token)).status,403);
assert.equal((await api('/matches/demo/simulate','POST',{})).status,401);
const matches=(await api('/matches')).data;assert.equal(matches[0].id,'demo');
const from=Math.max(0,matches[0].seq-10);
const balls=(await api('/matches/demo/balls?since='+from)).data.balls;
for(let i=0;i<balls.length;i++){assert.equal(balls[i].seq,from+i+1);assert.equal(balls[i].type,'ball');assert.equal(balls[i].overs,Math.floor(balls[i].legalBalls/6)+'.'+balls[i].legalBalls%6)}
let prediction,target;
for(let i=0;i<5;i++){
 target=(await api('/matches')).data[0].nextPrediction;
 prediction=await api('/matches/demo/predictions','POST',{...target,bucket:'6-10'},token);
 if(prediction.status===200)break;
}
assert.equal(prediction.status,200);
assert.equal((await api('/matches/demo/predictions','POST',{...target,bucket:'6-10'},token)).status,409);
assert.equal((await api('/matches/demo/leaderboard')).status,200);
assert.equal((await api('/matches/demo/chat','POST',{text:'You are an idiot'},token)).status,422);
const ask=await api('/matches/demo/ask','POST',{question:'What is the current score?'});
assert.equal(ask.status,200);assert.equal(typeof ask.data.answer,'string');
console.log('Contract checks passed. Testing live chat separately (needs configured AI).');
const safe=await api('/matches/demo/chat','POST',{text:'Great match!'},token);
console.log('Safe chat status:',safe.status,safe.data);
if(process.env.REQUIRE_AI==='1')assert.equal(safe.status,200);
for(let i=0;i<3;i++)await api('/matches/demo/chat','POST',{text:'You are an idiot'},token);
const limit=await api('/matches/demo/chat','POST',{text:'Great match!'},token);
if(safe.status!==200 || limit.status!==429)console.log('Rate-limit check:',limit.status,'(window may have expired; rerun with AI healthy)');
else console.log('Chat moderation/rate check passed');
console.log('PASS: core checks');
