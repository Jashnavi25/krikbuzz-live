package com.indiaaiopen.sdp.auth;
import com.fasterxml.jackson.databind.*;
import com.indiaaiopen.sdp.web.ApiUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import static com.indiaaiopen.sdp.web.ApiUtil.*;
@Service
public class AuthService {
 public record User(long id,String email,String name,String role){}
 private final JdbcTemplate db; private final ObjectMapper json;
 private final byte[] secret; private final BCryptPasswordEncoder bcrypt=new BCryptPasswordEncoder();
 private final Base64.Encoder enc=Base64.getUrlEncoder().withoutPadding();
 public AuthService(JdbcTemplate db,ObjectMapper json,@Value("${app.jwt-secret}") String secret){
  this.db=db;this.json=json;this.secret=secret.getBytes(StandardCharsets.UTF_8);
  if(this.secret.length<32)throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes");
 }
 @Bean ApplicationRunner seed(@Value("${app.admin-email}") String admin,@Value("${app.admin-password}") String pass,
 @Value("${app.fan-email}") String fan,@Value("${app.fan-password}") String fanPass){
  return args->{seedUser(admin,pass,"Demo administrator","admin");seedUser(fan,fanPass,"Demo fan","fan");};
 }
 private void seedUser(String email,String password,String name,String role){
  if(email.isBlank()||password.isBlank())return;
  validatePassword(password);
  db.update("INSERT INTO users(email,name,password_hash,role) VALUES(?,?,?,?) ON CONFLICT(email) DO NOTHING",email.toLowerCase(Locale.ROOT),name,bcrypt.encode(password),role);
 }
 private static void validatePassword(String p){
  if(p.length()<8||p.getBytes(StandardCharsets.UTF_8).length>72)throw error(400,"Password must be 8–72 UTF-8 bytes");
 }
 private String email(Map<String,Object> m){
  String e=required(m,"email",254).toLowerCase(Locale.ROOT);
  if(!e.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))throw error(400,"Invalid email");
  return e;
 }
 private String password(Map<String,Object> m){
  if(!(m.get("password") instanceof String p))throw error(400,"Invalid password");
  validatePassword(p);return p;
 }
 private User user(Map<String,Object> row){
  return new User(((Number)row.get("id")).longValue(),(String)row.get("email"),(String)row.get("name"),(String)row.get("role"));
 }
 private Map<String,Object> byEmail(String email){
  List<Map<String,Object>> rows=db.queryForList("SELECT * FROM users WHERE email=?",email);
  if(rows.isEmpty())throw error(401,"Invalid credentials");return rows.getFirst();
 }
 public Map<String,Object> signup(Map<String,Object> body){
  String e=email(body),p=password(body),n=required(body,"name",80);
  try {db.update("INSERT INTO users(email,name,password_hash,role) VALUES(?,?,?,'fan')",e,n,bcrypt.encode(p));}
  catch(DuplicateKeyException ex){throw error(409,"Email already registered");}
  return session(user(byEmail(e)));
 }
 public Map<String,Object> login(Map<String,Object> body){
  String e=email(body),p=password(body);
  var row=byEmail(e);
  if(!bcrypt.matches(p,(String)row.get("password_hash")))throw error(401,"Invalid credentials");
  return session(user(row));
 }
 private String b64(byte[] bytes){return enc.encodeToString(bytes);}
 private byte[] sign(String input) throws Exception {
  Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(secret,"HmacSHA256"));
  return m.doFinal(input.getBytes(StandardCharsets.UTF_8));
 }
 private Map<String,Object> session(User u){
  try{
   String h=b64(json.writeValueAsBytes(map("alg","HS256","typ","JWT")));
   String p=b64(json.writeValueAsBytes(map("sub",String.valueOf(u.id()),"exp",Instant.now().getEpochSecond()+86400)));
   String signed=h+"."+p;return map("token",signed+"."+b64(sign(signed)),"user",u);
  }catch(Exception e){throw error(500,"Token creation failed");}
 }
 public User require(String header){
  try{
   if(header==null||!header.startsWith("Bearer "))throw new IllegalArgumentException();
   String[] parts=header.substring(7).split("\\.");
   if(parts.length!=3||!MessageDigest.isEqual(sign(parts[0]+"."+parts[1]),Base64.getUrlDecoder().decode(parts[2])))throw new IllegalArgumentException();
   JsonNode claims=json.readTree(Base64.getUrlDecoder().decode(parts[1]));
   if(claims.path("exp").asLong()<=Instant.now().getEpochSecond())throw new IllegalArgumentException();
   long id=Long.parseLong(claims.path("sub").asText());
   return user(db.queryForMap("SELECT id,email,name,role FROM users WHERE id=?",id));
  }catch(Exception e){throw error(401,"Please sign in");}
 }
 public void requireAdmin(String header){if(!require(header).role().equals("admin"))throw error(403,"Admin only");}
}
