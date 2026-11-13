import java.util.Random;
import java.time.*;
class CanonicalProfiles {
 public static void main(String[] args) {
  for(int n:new int[]{36,2000,10000}) {
   Random rnd=new Random(n); LocalDate first=LocalDate.of(2021,10,27); ZoneId zone=ZoneId.of("Europe/Paris");
   int sessions=0;long minimum=Long.MAX_VALUE,maximum=0;
   for(int i=0;i<n;i++) {
    LocalDate day=first.plusDays(((long)i*1826/n+rnd.nextInt(2))%1826);
    long at=day.atTime(rnd.nextInt(19)+5,rnd.nextInt(60)).atZone(zone).toInstant().toEpochMilli();
    minimum=Math.min(minimum,at);maximum=Math.max(maximum,at);
    int sport=rnd.nextInt(5);
    if(sport==4){sessions++;for(int set=1;set<=3;set++)rnd.nextInt(50);}
    else {rnd.nextInt(1800);rnd.nextInt(80);}
   }
   System.out.printf("%d sessions=%d sets=%d first=%d last=%d%n",n,sessions,sessions*3,minimum,maximum);
  }
 }
}
