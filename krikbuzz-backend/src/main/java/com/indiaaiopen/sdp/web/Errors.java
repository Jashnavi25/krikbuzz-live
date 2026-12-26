package com.indiaaiopen.sdp.web;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
@RestControllerAdvice
public class Errors {
 @ExceptionHandler(ResponseStatusException.class)
 public ResponseEntity<Map<String,Object>> error(ResponseStatusException e){
  return ResponseEntity.status(e.getStatusCode()).body(ApiUtil.map("error",e.getReason()));
 }
}
