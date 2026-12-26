package com.indiaaiopen.sdp.match;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.indiaaiopen.sdp.ai.AiService;
import com.indiaaiopen.sdp.auth.AuthService.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.WebSocketSession;
import java.util.*;
import java.util.concurrent.*;
import java.time.Instant;
import static com.indiaaiopen.sdp.web.ApiUtil.*;
@Service
public class MatchService {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final ObjectMapper json;
 private final Hub hub;private final AiService ai;
 private final Random rng=new Random();
 private final ExecutorService commentary=Executors.newFixedThreadPool(3);
 private final Map<Long,ArrayDeque<Long>> chatRate=new HashMap<>();
 private static final String[] INDIA={"Rohan","Arjun","Dev","Kabir","Neel","Vikram","Aman","Ishaan","Kiran","Ravi","Jay"};
 private static final String[] AUS={"Oliver","Jack","Liam","Noah","Max","Leo","Ben","Finn","Tom","Ethan","Sam"};
 public MatchService(JdbcTemplate db,TransactionTemplate tx,ObjectMapper json,Hub hub,AiService ai){
  this.db=db;this.tx=tx;this.json=json;this.hub=hub;this.ai=ai;
 }
 private Map<String,Object> decode(String value){
  try{return json.readValue(value,new TypeReference<Map<String,Object>>(){});}catch(Exception e){throw new IllegalStateException(e);}
 }
 private String encode(Map<String,Object> ball){try{return json.writeValueAsString(ball);}catch(Exception e){throw new IllegalStateException(e);}}
 private Map<String,Object> readBall(Map<String,Object> row){
  var ball=decode((String)row.get("payload"));
  if(row.get("commentary")!=null){ball.put("commentary",row.get("commentary"));ball.put("commentarySource",row.get("commentary_source"));}
  return ball;
 }
 private int n(Map<String,Object> m,String k){return ((Number)m.getOrDefault(k,0)).intValue();}
 private long l(Map<String,Object> m,String k){return ((Number)m.getOrDefault(k,0)).longValue();}
 private Map<String,Object> last(){
  var rows=db.queryForList("SELECT payload,commentary,commentary_source FROM balls WHERE match_id='demo' ORDER BY seq DESC LIMIT 1");
  return rows.isEmpty()?map("seq",0L,"innings",1,"score",0,"wickets",0,"legalBalls",0,"striker",0,"nonStriker",1,"nextBatter",2,"inningsEnded",false):readBall(rows.getFirst());
 }
 public synchronized List<Map<String,Object>> balls(long since){
  if(since<0)throw error(400,"since must be nonnegative");
  return db.queryForList("SELECT payload,commentary,commentary_source FROM balls WHERE match_id='demo' AND seq>? ORDER BY seq",since).stream().map(this::readBall).toList();
 }
 public synchronized void subscribe(WebSocketSession session,long since){
  List<Map<String,Object>> replay=balls(since); // lock excludes commits and publication during replay enqueue
  Hub.Peer peer=hub.attach(session);
  replay.forEach(b->hub.send(peer,b));
 }
 public synchronized Map<String,Object> snapshot(){
  var p=last();int innings=n(p,"innings"),legal=n(p,"legalBalls"),over=legal/6+1;
  boolean ended=Boolean.TRUE.equals(p.get("inningsEnded"));
  int targetInnings=innings,targetOver=over;
  if(ended){targetInnings++;targetOver=1;}
  else {
   var started=db.queryForObject("SELECT count(*) FROM balls WHERE match_id='demo' AND innings=? AND over_no=?",Long.class,innings,over);
   if(started!=null&&started>0){targetOver++;if(targetOver>20){targetInnings++;targetOver=1;}}
  }
  return map("id","demo","name","India vs Australia","teamA","India","teamB","Australia","status","live",
   "innings",innings,"battingTeam",innings%2==1?"India":"Australia","score",n(p,"score"),"runs",n(p,"score"),
   "wickets",n(p,"wickets"),"legalBalls",legal,"overs",Scoring.overs(legal),"runRate",Scoring.runRate(n(p,"score"),legal),
   "seq",l(p,"seq"),"nextPrediction",map("innings",targetInnings,"over",targetOver),"lastBall",p);
 }
 @Scheduled(fixedRateString="${app.ball-ms}",initialDelay=1000)
 public void tick(){simulate();}
 public synchronized Map<String,Object> simulate(){
  Map<String,Object> ball=tx.execute(status->{
   var p=last();boolean fresh=Boolean.TRUE.equals(p.get("inningsEnded"));
   int innings=n(p,"innings")+(fresh?1:0),legal=fresh?0:n(p,"legalBalls");
   int score=fresh?0:n(p,"score"),wickets=fresh?0:n(p,"wickets");
   int striker=fresh?0:n(p,"striker"),non=fresh?1:n(p,"nonStriker"),next=fresh?2:n(p,"nextBatter");
   int over=legal/6+1,delivery=legal%6+1;
   String[] roster=innings%2==1?INDIA:AUS;String batter=roster[Math.min(striker,10)];
   int random=rng.nextInt(100);
   boolean wide=random<5,wicket=random>=5&&random<10;
   int runs=wide?1:wicket?0:random<36?0:random<70?1:random<84?2:random<94?4:6;
   int batterRuns=wide?0:runs;
   String outcome=wide?"Wide":wicket?"Wicket":runs==0?"Dot ball":runs==4?"Four":runs==6?"Six":runs==1?"Single":"Two runs";
   score+=runs;if(!wide)legal++;if(wicket){wickets++;striker=Math.min(next++,10);}
   if(!wide&&!wicket&&runs%2==1){int tmp=striker;striker=non;non=tmp;}
   boolean overFinished=!wide&&legal%6==0;
   if(overFinished){int tmp=striker;striker=non;non=tmp;}
   boolean ended=legal>=120||wickets>=10;
   long seq=l(p,"seq")+1;
   var b=map("type","ball","matchId","demo","seq",seq,"innings",innings,"cycle",(innings+1)/2,
    "over",over,"ball",delivery,"ballNumber",delivery,"runs",runs,"batterRuns",batterRuns,"batter",batter,
    "legal",!wide,"wicket",wicket,"outcome",outcome,"score",score,"wickets",wickets,"legalBalls",legal,
    "overs",Scoring.overs(legal),"runRate",Scoring.runRate(score,legal),"battingTeam",innings%2==1?"India":"Australia",
    "inningsEnded",ended,"striker",striker,"nonStriker",non,"nextBatter",next,"timestamp",Instant.now().toString());
   b.put("scoreboard",map("runs",score,"wickets",wickets,"overs",Scoring.overs(legal),"runRate",Scoring.runRate(score,legal)));
   db.update("INSERT INTO balls(match_id,seq,innings,over_no,runs,batter_runs,batter,legal,payload) VALUES('demo',?,?,?,?,?,?,?,?)",
     seq,innings,over,runs,batterRuns,batter,!wide,encode(b));
   if(overFinished||ended){
    int total=db.queryForObject("SELECT COALESCE(sum(runs),0)::integer FROM balls WHERE match_id='demo' AND innings=? AND over_no=?",Integer.class,innings,over);
    String actual=Scoring.bucket(total);
    for(String bucket:List.of("0-5","6-10","11+"))
     db.update("UPDATE predictions SET points=? WHERE match_id='demo' AND innings=? AND over_no=? AND bucket=? AND points IS NULL",Scoring.points(bucket,actual),innings,over,bucket);
    if(ended)db.update("UPDATE predictions SET points=0 WHERE match_id='demo' AND innings=? AND over_no>? AND points IS NULL",innings,over);
   }
   return b;
  });
  hub.publish(ball); // transaction committed before publication
  if(Boolean.TRUE.equals(ball.get("inningsEnded"))||n(ball,"legalBalls")%6==0)hub.publish(map("type","leaderboard","leaderboard",leaderboard()));
  var input=new LinkedHashMap<>(ball);
  commentary.submit(()->{
   var line=ai.commentary(input);
   db.update("UPDATE balls SET commentary=?,commentary_source=? WHERE match_id='demo' AND seq=?",line.text(),line.source(),l(input,"seq"));
   hub.publish(map("type","commentary","seq",l(input,"seq"),"commentary",line.text(),"commentarySource",line.source()));
  });
  return ball;
 }
 public synchronized Map<String,Object> predict(User user,int innings,int over,String bucket){
  if(innings<1||over<1||over>20||!List.of("0-5","6-10","11+").contains(bucket))throw error(400,"Invalid prediction");
  @SuppressWarnings("unchecked") var target=(Map<String,Object>)snapshot().get("nextPrediction");
  if(innings!=n(target,"innings")||over!=n(target,"over"))throw error(409,"Prediction locked or not yet open. Refresh next prediction.");
  try{db.update("INSERT INTO predictions(user_id,match_id,innings,over_no,bucket) VALUES(?,'demo',?,?,?)",user.id(),innings,over,bucket);}
  catch(org.springframework.dao.DuplicateKeyException ex){throw error(409,"You already predicted this over");}
  return map("innings",innings,"over",over,"bucket",bucket,"status","accepted");
 }
 public List<Map<String,Object>> leaderboard(){
  return db.queryForList("SELECT u.id AS \"userId\",u.name,COALESCE(sum(p.points),0) AS points,count(p.id) AS predictions FROM predictions p JOIN users u ON u.id=p.user_id WHERE p.match_id='demo' GROUP BY u.id,u.name ORDER BY points DESC,u.id LIMIT 100");
 }
 public List<Map<String,Object>> chatHistory(){
  return db.queryForList("SELECT * FROM (SELECT c.id,u.name,c.text,c.created_at AS \"createdAt\" FROM chat c JOIN users u ON u.id=c.user_id WHERE match_id='demo' ORDER BY c.id DESC LIMIT 50) recent ORDER BY id");
 }
 public Map<String,Object> chat(User user,String text){
  synchronized(chatRate){
   long now=System.currentTimeMillis();var q=chatRate.computeIfAbsent(user.id(),k->new ArrayDeque<>());
   while(!q.isEmpty()&&q.peekFirst()<=now-10000)q.removeFirst();
   if(q.size()>=5)throw error(429,"Maximum 5 messages per 10 seconds");
   q.addLast(now);
  }
  ai.moderate(text);
  long id=db.queryForObject("INSERT INTO chat(user_id,match_id,text) VALUES(?,'demo',?) RETURNING id",Long.class,user.id(),text);
  var msg=map("type","chat","id",id,"name",user.name(),"text",text,"createdAt",Instant.now().toString());
  hub.publish(msg);return msg;
 }
 public Map<String,Object> ask(String question){
  String type=ai.questionType(question);
  // All numeric answers are computed by Java/SQL. AI cannot write numbers or select arbitrary data.
  synchronized(this){
   var p=last();int innings=n(p,"innings"),score=n(p,"score"),legal=n(p,"legalBalls");
   String answer=switch(type){
    case "RATE"->"The current innings run rate is "+Scoring.runRate(score,legal)+" runs per over.";
    case "WICKETS"->"The current innings has "+n(p,"wickets")+" wickets lost.";
    case "SCORE"->"The current innings is "+score+"/"+n(p,"wickets")+" after "+Scoring.overs(legal)+" overs.";
    case "TOP"->{
     var rows=db.queryForList("SELECT batter,sum(batter_runs) AS runs FROM balls WHERE match_id='demo' AND innings=? GROUP BY batter ORDER BY runs DESC,batter LIMIT 1",innings);
     yield rows.isEmpty()?"No batting data is available yet.":rows.getFirst().get("batter")+" is the current innings top scorer with "+rows.getFirst().get("runs")+" batting runs (ties shown alphabetically).";
    }
    default->"The stored match data cannot answer that question. Ask about the current score, run rate, wickets or top scorer.";
   };return map("answer",answer,"seq",l(p,"seq"));
  }
 }
}
