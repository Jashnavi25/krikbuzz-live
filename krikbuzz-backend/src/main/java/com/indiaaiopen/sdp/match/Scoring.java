package com.indiaaiopen.sdp.match;
import java.math.BigDecimal;
import java.math.RoundingMode;
public final class Scoring {
 private Scoring(){}
 public static String overs(int legal){return legal/6+"."+legal%6;}
 public static double runRate(int runs,int legal){
  return legal==0?0:BigDecimal.valueOf(runs*6.0/legal).setScale(2,RoundingMode.HALF_UP).doubleValue();
 }
 public static String bucket(int runs){return runs<=5?"0-5":runs<=10?"6-10":"11+";}
 private static int index(String b){return switch(b){case "0-5"->0;case "6-10"->1;case "11+"->2;default->throw new IllegalArgumentException("Invalid bucket");};}
 public static int points(String predicted,String actual){int d=Math.abs(index(predicted)-index(actual));return d==0?10:d==1?3:0;}
}
