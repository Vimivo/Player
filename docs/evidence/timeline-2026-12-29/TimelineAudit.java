import dev.vimivo.playback.SeekController;
class TimelineAudit {
 public static void main(String[] args){
  for(long gap:new long[]{500,750,751,1200,1500,1501,5000}){
   var c=new SeekController((ms,exact)->{},750,3000);
   c.onEngineReport(0,60000L,true,false,0);
   c.seekTo(20000+gap,10);c.seekTo(20000,50);
   boolean early=c.onEngineReport(20000+gap,60000L,true,false,100);
   c.onEngineReport(0,60000L,true,true,150);
   boolean late=c.onEngineReport(20000+gap,60000L,true,false,400);
   System.out.println(gap+","+early+","+late+","+c.getCurrent().getPendingMillis());
  }
 }
}
