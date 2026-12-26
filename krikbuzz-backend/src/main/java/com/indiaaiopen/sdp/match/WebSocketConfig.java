package com.indiaaiopen.sdp.match;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
 private final MatchService matches;private final Hub hub;private final String origins;
 public WebSocketConfig(MatchService matches,Hub hub,@Value("${app.origins}") String origins){this.matches=matches;this.hub=hub;this.origins=origins;}
 public void registerWebSocketHandlers(WebSocketHandlerRegistry registry){
  registry.addHandler(new TextWebSocketHandler(){
   @Override public void afterConnectionEstablished(WebSocketSession session)throws Exception{
    try{
     var query=UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
     if(!"demo".equals(query.getFirst("matchId")))throw new IllegalArgumentException();
     String since=query.getFirst("since");long value=since==null?0:Long.parseLong(since);
     matches.subscribe(session,value);
    }catch(Exception e){hub.drop(session.getId());if(session.isOpen())session.close(CloseStatus.BAD_DATA);}
   }
   @Override public void afterConnectionClosed(WebSocketSession session,CloseStatus status){hub.drop(session.getId());}
   @Override public void handleTransportError(WebSocketSession session,Throwable e){hub.drop(session.getId());}
  },"/ws").setAllowedOriginPatterns(origins.split(","));
 }
}
