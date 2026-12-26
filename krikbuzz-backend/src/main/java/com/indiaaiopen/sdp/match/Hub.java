package com.indiaaiopen.sdp.match;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import java.util.*;
import java.util.concurrent.*;
@Component
public class Hub {
 private final ObjectMapper json;
 private final ConcurrentMap<String,Peer> peers=new ConcurrentHashMap<>();
 public Hub(ObjectMapper json){this.json=json;}
 public final class Peer {
  final WebSocketSession session;
  final BlockingQueue<String> queue=new LinkedBlockingQueue<>(50000);
  Peer(WebSocketSession s){session=s;Thread.startVirtualThread(this::sendLoop);}
  private void sendLoop(){
   try{while(session.isOpen()){String message=queue.poll(10,TimeUnit.SECONDS);if(message!=null)session.sendMessage(new TextMessage(message));}}
   catch(Exception ignored){}finally{drop(session.getId());}
  }
  void enqueue(String message){
   if(!queue.offer(message)){drop(session.getId());try{session.close(CloseStatus.SESSION_NOT_RELIABLE);}catch(Exception ignored){}}
  }
 }
 public Peer attach(WebSocketSession s){Peer p=new Peer(s);peers.put(s.getId(),p);return p;}
 public void send(Peer p,Map<String,Object> msg){try{p.enqueue(json.writeValueAsString(msg));}catch(Exception e){throw new IllegalStateException(e);}}
 public void publish(Map<String,Object> msg){
  try{String payload=json.writeValueAsString(msg);peers.values().forEach(p->p.enqueue(payload));}
  catch(Exception e){throw new IllegalStateException(e);}
 }
 public void drop(String id){Peer p=peers.remove(id);if(p!=null&&p.session.isOpen())try{p.session.close();}catch(Exception ignored){}}
}
