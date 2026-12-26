package com.indiaaiopen.sdp.auth;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
 private final AuthService auth;
 public AuthController(AuthService auth){this.auth=auth;}
 @PostMapping("/signup") Map<String,Object> signup(@RequestBody Map<String,Object> body){return auth.signup(body);}
 @PostMapping("/login") Map<String,Object> login(@RequestBody Map<String,Object> body){return auth.login(body);}
}
