import dev.vimivo.desktop.playback.MpvAudioChain;
import dev.vimivo.playback.SeekController;
import java.util.*;
class ControlProbe {
 public static void main(String[] args){
  var filters=new ArrayList<String>();
  var audio=new MpvAudioChain(s->{filters.add(s);return kotlin.Unit.INSTANCE;});
  for(int n=0;n<=100;n++) audio.setVolume(n/100f);
  System.out.println("0-100% filter callbacks="+filters.size()+" distinct="+new HashSet<>(filters).size());
  var events=new ArrayList<String>();
  var c=new SeekController((ms,exact)->events.add(ms+" exact="+exact),750,3000);
  c.onEngineReport(0,60000L,true,false,0);
  c.beginScrub(2000); c.moveScrub(3000); c.finishScrub(3000,200);
  System.out.println("Android release sequence "+events);
  c.seekTo(50000,400); c.seekTo(5000,420);
  c.onEngineReport(0,60000L,true,true,430);
  System.out.println("Earlier 50s report confirms later 5s target="+c.onEngineReport(50000,60000L,true,false,920));
  c.seekTo(40000,1000);c.onEngineReport(5000,60000L,true,true,11000);
  System.out.println("Target held after 10s of seeking="+c.getCurrent().getPendingMillis());
 }
}
