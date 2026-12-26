package com.indiaaiopen.sdp.match;
import com.indiaaiopen.sdp.auth.AuthService;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static com.indiaaiopen.sdp.web.ApiUtil.*;
@RestController
@RequestMapping("/api")
public class MatchController {
 private final MatchService matches;private final AuthService auth;
 public MatchController(MatchService matches,AuthService auth){this.matches=matches;this.auth=auth;}
 @GetMapping("/health") Map<String,Object> health(){return map("status","ok");}
 @GetMapping("/matches") List<Map<String,Object>> all(){return List.of(matches.snapshot());}
 @GetMapping("/matches/{id}/balls") Map<String,Object> balls(@PathVariable String id,@RequestParam(defaultValue="0")long since){match(id);return map("balls",matches.balls(since));}
 @GetMapping("/matches/{id}/recent") Map<String,Object> recent(@PathVariable String id){match(id);long seq=((Number)matches.snapshot().get("seq")).longValue();return map("balls",matches.balls(Math.max(0,seq-40)));}
 @PostMapping("/matches/{id}/predictions") Map<String,Object> predict(@PathVariable String id,@RequestHeader(value="Authorization",required=false)String token,@RequestBody Map<String,Object> body){match(id);return matches.predict(auth.require(token),integer(body,"innings"),integer(body,"over"),required(body,"bucket",5));}
 @GetMapping("/matches/{id}/leaderboard") List<Map<String,Object>> ranks(@PathVariable String id){match(id);return matches.leaderboard();}
 @GetMapping("/matches/{id}/chat") List<Map<String,Object>> history(@PathVariable String id){match(id);return matches.chatHistory();}
 @PostMapping("/matches/{id}/chat") Map<String,Object> chat(@PathVariable String id,@RequestHeader(value="Authorization",required=false)String token,@RequestBody Map<String,Object> body){match(id);return matches.chat(auth.require(token),required(body,"text",500));}
 @PostMapping("/matches/{id}/ask") Map<String,Object> ask(@PathVariable String id,@RequestBody Map<String,Object> body){match(id);return matches.ask(required(body,"question",500));}
 @PostMapping("/matches/{id}/simulate") Map<String,Object> simulate(@PathVariable String id,@RequestHeader(value="Authorization",required=false)String token){match(id);auth.requireAdmin(token);return matches.simulate();}
}
