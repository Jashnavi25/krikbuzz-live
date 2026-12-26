package com.indiaaiopen.sdp.match;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ScoringTest {
 @Test void oversUseOnlyLegalDeliveries(){assertEquals("15.2",Scoring.overs(92));assertEquals("0.0",Scoring.overs(0));assertEquals("1.0",Scoring.overs(6));}
 @Test void runRateUsesBallsRatherThanDecimalOvers(){assertEquals(8.35,Scoring.runRate(128,92));assertEquals(0,Scoring.runRate(1,0));}
 @Test void buckets(){assertEquals("0-5",Scoring.bucket(5));assertEquals("6-10",Scoring.bucket(6));assertEquals("6-10",Scoring.bucket(10));assertEquals("11+",Scoring.bucket(11));}
 @Test void points(){assertEquals(10,Scoring.points("6-10","6-10"));assertEquals(3,Scoring.points("0-5","6-10"));assertEquals(0,Scoring.points("0-5","11+"));}
}
