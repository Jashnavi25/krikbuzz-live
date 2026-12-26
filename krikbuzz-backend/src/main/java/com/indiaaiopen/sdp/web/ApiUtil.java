package com.indiaaiopen.sdp.web;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
public final class ApiUtil {
 private ApiUtil(){}
 public static Map<String,Object> map(Object... pairs){
  Map<String,Object> m=new LinkedHashMap<>();
  for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);
  return m;
 }
 public static ResponseStatusException error(int status,String message){
  return new ResponseStatusException(HttpStatus.valueOf(status),message);
 }
 public static String required(Map<String,Object> body,String key,int max){
  Object value=body.get(key);
  if(!(value instanceof String s)||s.trim().isEmpty()||s.length()>max)throw error(400,"Invalid "+key);
  return s.trim();
 }
 public static int integer(Map<String,Object> body,String key){
  Object x=body.get(key);
  if(!(x instanceof Integer i))throw error(400,"Invalid "+key);
  return i;
 }
 public static void match(String id){if(!"demo".equals(id))throw error(404,"Match not found");}
}
